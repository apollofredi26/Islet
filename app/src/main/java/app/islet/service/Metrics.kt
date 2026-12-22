package app.islet.service

import android.app.Notification
import android.content.Context
import android.os.SystemClock
import androidx.annotation.RequiresApi
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Android 17 `Notification.MetricStyle` – used by the Clock app for timers and stopwatches
 * (and by other apps for live updates). Values are only reachable through the public style
 * object, so the builder is recovered from the posted notification.
 */
@RequiresApi(37)
object MetricReader {
    /** A running or paused timer/stopwatch taken from a TimeDifference metric. */
    class Timing(
        val label: String?,
        val isTimer: Boolean,
        /** Wall time of zero: the end of a timer, the start of a stopwatch. */
        val zeroWall: Long?,
        /** Frozen duration while paused (remaining for timers, elapsed for stopwatches). */
        val pausedMs: Long?,
    )

    private fun style(context: Context, n: Notification): Notification.MetricStyle? = runCatching {
        Notification.Builder.recoverBuilder(context, n).style as? Notification.MetricStyle
    }.getOrNull()

    /** Critical metric first, then the rest in order. */
    fun metrics(context: Context, n: Notification): List<Notification.Metric> {
        val s = style(context, n) ?: return emptyList()
        val all = runCatching { s.metrics.orEmpty() }.getOrDefault(emptyList())
        val critical = runCatching { s.criticalMetric }.getOrNull()
        return (listOfNotNull(critical) + all).distinct()
    }

    fun timing(context: Context, n: Notification): Timing? {
        val metric = metrics(context, n).firstOrNull { it.value is Notification.Metric.TimeDifference } ?: return null
        val td = metric.value as Notification.Metric.TimeDifference
        val nowWall = System.currentTimeMillis()
        val nowEl = SystemClock.elapsedRealtime()
        val zero = td.zeroTime?.toEpochMilli() ?: td.zeroElapsedRealtime?.let { nowWall + (it - nowEl) }
        return Timing(
            label = metric.label?.toString()?.trim()?.takeIf { it.isNotEmpty() },
            isTimer = td.isTimer,
            zeroWall = zero,
            pausedMs = td.pausedDuration?.toMillis(),
        )
    }

    /** First metric that isn't a time difference, as short text ("12 min", "3 Stopps", "14:05"). */
    fun shortText(context: Context, n: Notification): String? =
        metrics(context, n).firstNotNullOfOrNull { format(it.value) }

    fun firstLabel(context: Context, n: Notification): String? =
        metrics(context, n).firstNotNullOfOrNull { it.label?.toString()?.trim()?.takeIf { l -> l.isNotEmpty() } }

    private fun withUnit(value: String, unit: CharSequence?) = if (unit.isNullOrBlank()) value else "$value $unit"

    private fun format(v: Notification.Metric.MetricValue?): String? = when (v) {
        is Notification.Metric.FixedText -> withUnit(v.value.toString(), v.unit)
        is Notification.Metric.FixedInt -> withUnit(v.value.toString(), v.unit)
        is Notification.Metric.FixedFloat -> withUnit("%.${v.maxFractionDigits.coerceIn(0, 3)}f".format(v.value), v.unit)
        is Notification.Metric.FixedTime -> v.value.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
        is Notification.Metric.FixedDate -> v.value.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
        else -> null
    }

    /** For the diagnostics report. */
    fun describe(context: Context, n: Notification): String =
        metrics(context, n).joinToString(" | ") { "\"${it.label}\"=${it.value}" }.ifEmpty { "–" }
}

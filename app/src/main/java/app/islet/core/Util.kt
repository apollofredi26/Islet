package app.islet.core

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import app.islet.data.SettingsStore
import kotlin.math.max
import kotlin.math.roundToInt

object Launch {
    @SuppressLint("InlinedApi", "WrongConstant")
    private fun options(): Bundle? {
        if (Build.VERSION.SDK_INT < 34) return null
        val opts = ActivityOptions.makeBasic()
        try {
            if (Build.VERSION.SDK_INT >= 36) {
                opts.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS)
            } else {
                @Suppress("DEPRECATION")
                opts.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            }
        } catch (_: Throwable) {
            @Suppress("DEPRECATION")
            runCatching { opts.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED) }
        }
        return opts.toBundle()
    }

    fun pendingIntent(context: Context, pi: PendingIntent?): Boolean {
        if (pi == null) return false
        return try {
            pi.send(context, 0, null, null, null, null, options())
            true
        } catch (_: Exception) {
            false
        }
    }

    fun app(context: Context, packageName: String?): Boolean {
        if (packageName == null) return false
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return runCatching { context.startActivity(intent) }.isSuccess
    }
}

object Haptics {
    private fun perform(context: Context, effect: Int) {
        if (!SettingsStore.current.haptics) return
        val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
        if (!vibrator.hasVibrator()) return
        runCatching { vibrator.vibrate(VibrationEffect.createPredefined(effect)) }
    }

    /** Very light, soft click for touching the island. */
    fun press(context: Context) {
        if (!SettingsStore.current.haptics) return
        val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
        if (!vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)) return tick(context)
        runCatching {
            vibrator.vibrate(
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, PRESS_SCALE)
                    .compose()
            )
        }
    }

    private const val PRESS_SCALE = 0.4f

    /** Ticks that grow stronger and closer while the finger keeps resting on the island. */
    fun charge(context: Context) = compose(
        context, VibrationEffect.EFFECT_TICK,
        Triple(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.25f, 0),
        Triple(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.40f, 105),
        Triple(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.55f, 85),
        Triple(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.75f, 65),
        Triple(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.95f, 45),
    )

    /** "Get off at the next stop": must be felt in a pocket. */
    fun nextStop(context: Context) = compose(
        context, VibrationEffect.EFFECT_DOUBLE_CLICK,
        *Array(6) { i -> Triple(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, if (i == 0) 0 else if (i % 2 == 1) 90 else 260) },
    )

    /** The shackle jumps up and hits its stop. */
    fun unlock(context: Context) = compose(
        context, VibrationEffect.EFFECT_CLICK,
        Triple(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.9f, 0),
        Triple(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.7f, 70),
    )

    /** One full click, then the wave of light runs out under the finger. */
    fun ignite(context: Context) = compose(
        context, VibrationEffect.EFFECT_HEAVY_CLICK,
        Triple(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 0),
        Triple(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.7f, 55),
        Triple(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.45f, 60),
        Triple(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.25f, 70),
    )

    /** Every alert has its own touch, timed to what the 3D object does. */
    fun alert(context: Context, alert: IslandAlert) {
        if (!SettingsStore.current.on(alert.topic, Style.Buzz)) return
        val tick = VibrationEffect.Composition.PRIMITIVE_LOW_TICK
        val click = VibrationEffect.Composition.PRIMITIVE_CLICK
        when (alert) {
            is ChargingAlert ->
                if (alert.low) compose(context, VibrationEffect.EFFECT_DOUBLE_CLICK, Triple(click, 0.5f, 0), Triple(click, 0.35f, 130))
                // Wireless: the magnets lock with a row of small clicks and one big one.
                else if (alert.wireless) compose(
                    context, VibrationEffect.EFFECT_HEAVY_CLICK,
                    Triple(tick, 0.5f, 110), Triple(tick, 0.5f, 190), Triple(tick, 0.7f, 60), Triple(tick, 0.8f, 45), Triple(tick, 1f, 30), Triple(click, 1f, 25), Triple(click, 0.5f, 330),
                )
                else compose(context, VibrationEffect.EFFECT_CLICK, Triple(click, 0.6f, 110), Triple(tick, 0.4f, 90), Triple(tick, 0.6f, 80), Triple(click, 0.6f, 560))
            // Bell swings, then the bar hits it.
            is RingerAlert -> if (alert.mode == 0) compose(context, VibrationEffect.EFFECT_CLICK, Triple(tick, 0.6f, 110), Triple(click, 1f, 510), Triple(tick, 0.6f, 230))
            is PaymentAlert -> compose(context, VibrationEffect.EFFECT_DOUBLE_CLICK, Triple(tick, 0.6f, 110), Triple(click, 0.5f, 720), Triple(click, 0.7f, 420), Triple(click, 1f, 90))
            is TransferDoneAlert -> compose(context, VibrationEffect.EFFECT_DOUBLE_CLICK, Triple(tick, 0.6f, 110), Triple(click, 0.6f, 1080), Triple(click, 0.9f, 90))
            is AirplaneAlert, is BluetoothAlert, is FocusAlert -> compose(context, VibrationEffect.EFFECT_TICK, Triple(tick, 0.7f, 110), Triple(click, 0.6f, 740))
            is NetworkAlert -> if (!alert.online) compose(context, VibrationEffect.EFFECT_TICK, Triple(click, 0.6f, 900))
            is NotificationAlert -> compose(context, VibrationEffect.EFFECT_TICK, Triple(tick, 0.6f, 110), Triple(click, 0.45f, 740))
            is UnlockAlert -> Unit
        }
    }

    fun cancel(context: Context) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator?.cancel()
    }

    /** Plays (primitive, strength, pause before it in ms). */
    private fun compose(context: Context, fallback: Int, vararg steps: Triple<Int, Float, Int>) {
        if (!SettingsStore.current.haptics) return
        val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
        if (!vibrator.areAllPrimitivesSupported(*steps.map { it.first }.distinct().toIntArray())) return perform(context, fallback)
        runCatching {
            val c = VibrationEffect.startComposition()
            steps.forEach { (primitive, scale, pause) -> c.addPrimitive(primitive, scale, pause) }
            vibrator.vibrate(c.compose())
        }
    }

    fun tick(context: Context) = perform(context, VibrationEffect.EFFECT_TICK)
    fun click(context: Context) = perform(context, VibrationEffect.EFFECT_CLICK)
    fun heavy(context: Context) = perform(context, VibrationEffect.EFFECT_HEAVY_CLICK)
}

object IconLoader {
    fun load(context: Context, icon: Icon?, maxPx: Int = 128): ImageBitmap? {
        if (icon == null) return null
        return runCatching {
            val d = icon.loadDrawable(context) ?: return null
            val iw = d.intrinsicWidth.takeIf { it > 0 } ?: maxPx
            val ih = d.intrinsicHeight.takeIf { it > 0 } ?: maxPx
            val scale = maxPx.toFloat() / max(iw, ih)
            d.toBitmap(max(1, (iw * scale).roundToInt()), max(1, (ih * scale).roundToInt()), Bitmap.Config.ARGB_8888).asImageBitmap()
        }.getOrNull()
    }
}

object AppInfo {
    private val icons = LruCache<String, ImageBitmap>(48)
    private val labels = LruCache<String, String>(96)

    fun icon(context: Context, packageName: String?): ImageBitmap? {
        if (packageName == null) return null
        icons.get(packageName)?.let { return it }
        val bmp = runCatching {
            context.packageManager.getApplicationIcon(packageName).toBitmap(112, 112, Bitmap.Config.ARGB_8888).asImageBitmap()
        }.getOrNull() ?: return null
        icons.put(packageName, bmp)
        return bmp
    }

    fun label(context: Context, packageName: String?): String {
        if (packageName == null) return ""
        labels.get(packageName)?.let { return it }
        val l = runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        }.getOrDefault(packageName)
        labels.put(packageName, l)
        return l
    }
}

object ArtColors {
    /** A bright, saturated tint taken from the artwork – used for the waveform like on the original. */
    fun accent(bitmap: Bitmap): Int {
        val p = Palette.from(bitmap).maximumColorCount(16).generate()
        val base = p.vibrantSwatch?.rgb ?: p.lightVibrantSwatch?.rgb ?: p.dominantSwatch?.rgb ?: return IslandColors.White
        return forDarkBackground(base)
    }

    /** Up to four clearly different colours of the artwork, the most vivid first. */
    fun palette(bitmap: Bitmap): List<Int> {
        val p = Palette.from(bitmap).maximumColorCount(24).generate()
        val wanted = listOfNotNull(p.vibrantSwatch, p.lightVibrantSwatch, p.darkVibrantSwatch, p.mutedSwatch, p.dominantSwatch, p.lightMutedSwatch)
        val picked = mutableListOf<Int>()
        for (s in wanted) {
            if (picked.size == 4) break
            if (picked.none { ColorUtils.calculateContrast(it or 0xFF000000.toInt(), s.rgb or 0xFF000000.toInt()) < 1.25 && hueDistance(it, s.rgb) < 14f }) picked += s.rgb
        }
        return picked
    }

    private fun hueDistance(a: Int, b: Int): Float {
        val x = FloatArray(3).also { ColorUtils.colorToHSL(a, it) }
        val y = FloatArray(3).also { ColorUtils.colorToHSL(b, it) }
        val d = kotlin.math.abs(x[0] - y[0]) % 360f
        return kotlin.math.min(d, 360f - d)
    }

    fun forDarkBackground(color: Int): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        if (hsl[1] < 0.12f) {
            hsl[2] = 0.86f
        } else {
            hsl[1] = max(hsl[1], 0.5f)
            hsl[2] = hsl[2].coerceIn(0.58f, 0.74f)
        }
        return ColorUtils.HSLToColor(hsl)
    }
}

inline fun <reified T : Parcelable> Bundle.parcelableCompat(key: String): T? =
    if (Build.VERSION.SDK_INT >= 33) {
        getParcelable(key, T::class.java)
    } else {
        @Suppress("DEPRECATION")
        getParcelable(key) as? T
    }

inline fun <reified T : Parcelable> Intent.parcelableCompat(key: String): T? =
    if (Build.VERSION.SDK_INT >= 33) {
        getParcelableExtra(key, T::class.java)
    } else {
        @Suppress("DEPRECATION")
        getParcelableExtra(key) as? T
    }

fun roleFor(title: CharSequence?): ActionRole {
    // The French timer is a "minuteur", but that has nothing to do with adding a minute.
    val t = title?.toString()?.lowercase()?.trim()?.replace("minuteur", "timer")?.replace("minuterie", "timer") ?: return ActionRole.Generic
    fun has(vararg words: String) = words.any { t.contains(it) }
    return when {
        // "Répondre" also means to reply, for example with a text message.
        has("répondre", "décrocher") && has("sms", "message", "texto") -> ActionRole.Generic
        has("annehmen", "answer", "accept", "abheben", "répondre", "décrocher", "接听", "接聽", "接受") -> ActionRole.Answer
        has("ablehnen", "decline", "reject", "refuser", "rejeter", "拒") -> ActionRole.Decline
        has("auflegen", "hang up", "end call", "anruf beenden", "raccrocher", "fin à l’appel", "fin à l'appel", "terminer l’appel", "terminer l'appel", "挂断", "掛斷", "结束通话", "結束通話") -> ActionRole.HangUp
        has("stummschalten", "mute", "stumm", "muet", "silence", "couper le son", "couper le micro", "désactiver le micro", "désactiver le son", "réactiver le son", "静音", "靜音") -> ActionRole.Mute
        has("lautsprecher", "speaker", "haut-parleur", "扬声器", "揚聲器", "免提", "擴音", "喇叭") -> ActionRole.Speaker
        has("schlummer", "snooze", "répéter", "répétition", "reporter", "稍后提醒", "稍後提醒", "贪睡", "貪睡", "延后", "延後", "再响", "再響") -> ActionRole.Snooze
        has("pause", "pausier", "anhalten", "interrompre", "suspendre", "暂停", "暫停") -> ActionRole.Pause
        has("fortsetzen", "resume", "weiter", "start", "reprendre", "continuer", "démarrer", "lancer", "commencer", "réactiver", "继续", "繼續", "恢复", "恢復", "开始", "開始") -> ActionRole.Resume
        // Only the whole word: "retour" is something else, and so is the "Tour" of a hiking app.
        t == "tour" || t == "nouveau tour" || t == "intervalle" || has("runde", "lap", "计圈", "計圈", "分圈", "分段", "計次", "计次") -> ActionRole.Lap
        has("+1", "+ 1", "minute", "hinzufügen", "add", "ajouter", "分钟", "分鐘") -> ActionRole.Add
        has("stopp", "stop", "beenden", "zurücksetzen", "reset", "löschen", "delete", "schließen", "dismiss", "abbrechen", "cancel", "ausschalten", "arrêter", "arrêt", "terminer", "annuler", "réinitialiser", "supprimer", "effacer", "fermer", "ignorer", "désactiver", "éteindre", "停止", "结束", "結束", "重置", "重設", "删除", "刪除", "关闭", "關閉", "取消") -> ActionRole.Stop
        else -> ActionRole.Generic
    }
}

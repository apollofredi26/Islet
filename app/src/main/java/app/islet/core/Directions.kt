package app.islet.core

import android.graphics.Bitmap
import kotlin.math.abs

/** Reads distance and direction out of the text a navigation app shows, in German, English, French and Chinese. */
object Directions {
    private val DISTANCE = Regex("(?<![\\d.,])(\\d{1,4}(?:[.,]\\d{1,2})?)\\s?(km|m|mi|ft|yd|Meter|Kilometer|miles?|feet|m[eè]tres?|meters?|kilom[eè]tres?|kilometers?|yards?)(?![\\p{L}/])", RegexOption.IGNORE_CASE)

    // Chinese writes on without a space: "200米后右转".
    private val DISTANCE_ZH = Regex("(?<![\\d.,])(\\d{1,4}(?:[.,]\\d{1,2})?)\\s?(公里|千米|公尺|英里|英哩|英尺|英呎|码|碼|米)(?![/每])")

    private fun distance(text: String): MatchResult? =
        listOfNotNull(DISTANCE.find(text), DISTANCE_ZH.find(text)).minByOrNull { it.range.first }

    /** Metres to the next manoeuvre, null if the text names none. */
    fun meters(text: String): Float? {
        val hit = distance(text) ?: return null
        val value = hit.groupValues[1].replace(',', '.').toFloatOrNull() ?: return null
        return when (hit.groupValues[2].lowercase()) {
            "km", "kilometer", "kilometre", "kilometers", "kilometres", "kilomètre", "kilomètres", "公里", "千米" -> value * 1000f
            "mi", "mile", "miles", "英里", "英哩" -> value * 1609f
            "ft", "feet", "英尺", "英呎" -> value * 0.3048f
            "yd", "yard", "yards", "码", "碼" -> value * 0.9144f
            else -> value
        }
    }

    /** Whether the app writes miles, yards and feet; null if the text names no distance. */
    fun imperial(text: String): Boolean? =
        distance(text)?.groupValues?.get(2)?.lowercase()?.let { it.startsWith("mi") || it.startsWith("f") || it.startsWith("y") || it.startsWith("英") || it == "码" || it == "碼" }

    /** −1 = left … 0 = straight on … 1 = right, null if the text says nothing about it. */
    fun turn(text: String): Float? {
        val t = text.lowercase()
        fun has(vararg words: String) = words.any { Regex("(?<!\\p{L})$it(?!\\p{L})").containsMatchIn(t) }
        fun zh(vararg words: String) = words.any { it in t }
        val side = when {
            has("wenden", "kehrtwende", "u-turn", "demi-tour") || zh("掉头", "掉頭", "调头", "調頭", "迴轉", "回转") -> return -1.3f
            has("rechts", "right", "droite") || zh("右转", "右轉", "向右", "靠右", "右侧", "右側", "右前方", "右后方", "右後方") -> 1f
            has("links", "left", "gauche") || zh("左转", "左轉", "向左", "靠左", "左侧", "左側", "左前方", "左后方", "左後方") -> -1f
            has("geradeaus", "geradeausfahren", "weiter", "straight", "continue", "folgen", "tout droit", "continuez", "continuer", "poursuivez") || zh("直行", "继续前行", "繼續前進", "沿") -> return 0f
            else -> return null
        }
        return side * when {
            has("leicht", "halten", "halb", "slight", "slightly", "keep", "bear", "légèrement", "serrez", "serrer", "restez", "rester", "tenez") || zh("稍", "靠右", "靠左", "前方") -> 0.5f
            has("scharf", "sharp", "franchement", "complètement", "virage serré") || zh("急", "后方", "後方") -> 1.3f
            else -> 1f
        }
    }

    /**
     * Direction of a manoeuvre arrow, for apps that only put it into the picture: the head of the arrow
     * (upper half) lies to the right or left of its shaft (lower half).
     */
    fun turnOfArrow(icon: Bitmap): Float? {
        val soft = if (icon.config == Bitmap.Config.HARDWARE) icon.copy(Bitmap.Config.ARGB_8888, false) else icon
        val small = Bitmap.createScaledBitmap(soft, SIZE, SIZE, true)
        val px = IntArray(SIZE * SIZE)
        small.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE)
        val sum = FloatArray(2)
        val weight = FloatArray(2)
        for (y in 0 until SIZE) for (x in 0 until SIZE) {
            val a = (px[y * SIZE + x] ushr 24) / 255f
            val half = if (y < SIZE / 2) 0 else 1
            sum[half] += a * x
            weight[half] += a
        }
        val all = weight[0] + weight[1]
        // Empty, or a filled square without a readable shape.
        if (weight[0] < 4f || weight[1] < 4f || all > SIZE * SIZE * 0.9f) return null
        val lean = (sum[0] / weight[0] - sum[1] / weight[1]) / SIZE
        return if (abs(lean) < 0.055f) 0f else (lean * 5.5f).coerceIn(-1f, 1f)
    }

    private const val SIZE = 32
}

package app.islet.update

import org.json.JSONArray
import org.json.JSONObject

/** A newer version of Islet, with everything that is new since the installed one. */
data class Update(
    val version: String,
    val features: List<String>,
    val fixes: List<String>,
    val apk: String,
    val size: Long,
    /** Checksum of the file as GitHub states it, null = not stated. */
    val sha256: String?,
)

data class Notes(val features: List<String>, val fixes: List<String>)

/** Reads the list of releases that GitHub returns. Opens no connection, see [Github] for that. */
object Releases {
    const val REPO = "apollofredi26/Islet"
    const val PAGE = "https://github.com/$REPO/releases"
    const val LIST = "https://api.github.com/repos/$REPO/releases?per_page=30"
    private const val FILES = "$PAGE/download/"
    private const val APK = "Islet.apk"

    /** The newest version above [installed]. Who skipped some in between gets their news too. */
    fun newest(json: String, installed: String, language: String): Update? {
        val list = JSONArray(json)
        val newer = (0 until list.length()).map(list::getJSONObject)
            .filter { !it.optBoolean("draft") && numbers(version(it)) != null && compare(version(it), installed) > 0 && file(it) != null }
            .sortedWith { a, b -> compare(version(b), version(a)) }
        val first = newer.firstOrNull() ?: return null
        val file = file(first)!!
        val notes = newer.map { notes(it.optString("body"), language) }
        return Update(
            version = version(first),
            features = notes.flatMap { it.features }.take(MOST),
            fixes = notes.flatMap { it.fixes }.take(MOST),
            apk = file.getString("browser_download_url"),
            size = file.optLong("size"),
            sha256 = file.optString("digest").removePrefix("sha256:").takeIf { it.matches(Regex("[0-9a-f]{64}")) },
        )
    }

    private fun version(release: JSONObject) = release.optString("tag_name").removePrefix("v")

    /** Only the app itself, and only from the page of Islet. */
    private fun file(release: JSONObject): JSONObject? {
        val files = release.optJSONArray("assets") ?: return null
        return (0 until files.length()).map(files::getJSONObject)
            .firstOrNull { it.optString("name") == APK && it.optString("browser_download_url").startsWith(FILES) && it.optString("state") == "uploaded" }
    }

    /** A name instead of a number, as in 0.6.Christmas, comes after all numbers in its place and before 0.7. */
    private fun numbers(version: String): List<Int>? {
        val parts = version.split('.')
        if (parts.size < 2 || parts.take(2).any { it.toIntOrNull() == null } || parts.any(String::isBlank)) return null
        return parts.map { it.toIntOrNull() ?: Int.MAX_VALUE }
    }

    /** 0.10 is newer than 0.9.5, and 0.7 is the same as 0.7.0. */
    fun compare(a: String, b: String): Int {
        val x = numbers(a).orEmpty()
        val y = numbers(b).orEmpty()
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = x.getOrElse(i) { 0 }.compareTo(y.getOrElse(i) { 0 })
            if (d != 0) return d
        }
        return 0
    }

    /**
     * What is new, taken from the text of a release: the lists below the headings "New" and "Fixed".
     * Other languages stand in a comment that GitHub doesn't show, + for new and - for fixed:
     *
     *     <!-- islet:de
     *     + Neue Funktion
     *     - Behobener Fehler
     *     -->
     */
    fun notes(body: String, language: String): Notes {
        val text = body.replace("\r\n", "\n")
        Regex("<!--\\s*islet:${Regex.escape(language)}\\s*\\n(.*?)-->", RegexOption.DOT_MATCHES_ALL).find(text)?.let { block ->
            val lines = block.groupValues[1].lines().map(String::trim)
            fun after(sign: String) = lines.filter { it.startsWith(sign) }.map { clean(it.removePrefix(sign)) }.filter(String::isNotEmpty)
            val own = Notes(after("+ "), after("- "))
            if (own.features.isNotEmpty() || own.fixes.isNotEmpty()) return own
        }
        val features = mutableListOf<String>()
        val fixes = mutableListOf<String>()
        var target: MutableList<String>? = null
        for (line in text.replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "").lines()) {
            if (line.startsWith("#")) {
                target = when {
                    Regex("\\b(bugs?|fix(es|ed)?)\\b", RegexOption.IGNORE_CASE).containsMatchIn(line) -> fixes
                    Regex("\\b(new|features?)\\b", RegexOption.IGNORE_CASE).containsMatchIn(line) -> features
                    else -> null
                }
            } else if (line.startsWith("- ") || line.startsWith("* ")) clean(line.drop(2)).takeIf(String::isNotEmpty)?.let { target?.add(it) }
        }
        return Notes(features, fixes)
    }

    /** Links and pictures go, **bold** stays for the page. */
    private fun clean(text: String) = text
        .replace(Regex("!\\[[^\\]]*\\]\\([^)]*\\)"), "")
        .replace(Regex("\\[([^\\]]*)\\]\\([^)]*\\)"), "$1")
        .replace(Regex("<[^>]*>"), "")
        .replace("`", "")
        .trim().let { if (it.length > LONGEST) it.take(LONGEST).trimEnd() + "…" else it }

    private const val MOST = 20
    private const val LONGEST = 320
}

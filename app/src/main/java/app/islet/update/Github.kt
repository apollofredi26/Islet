package app.islet.update

import app.islet.data.SettingsStore
import java.io.IOException
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * The only place where Islet uses the internet, a test makes sure of that. It asks GitHub for the list of versions
 * and loads the file of one, and both only while the search for updates is switched on. Nothing is sent along:
 * no name of the phone, no identifier, no cookie.
 */
internal object Github {
    fun releases(): String = open(Releases.LIST, "application/vnd.github+json") { c -> c.inputStream.use { it.readBytes() }.decodeToString() }

    /** Writes the file to [out] and returns its checksum. */
    fun load(update: Update, out: OutputStream, onProgress: (Float) -> Unit): String = open(update.apk, "*/*") { c ->
        val sum = MessageDigest.getInstance("SHA-256")
        val total = update.size.takeIf { it > 0 } ?: c.contentLengthLong
        val buffer = ByteArray(64 * 1024)
        var done = 0L
        c.inputStream.use { input ->
            while (true) {
                if (Thread.interrupted()) throw InterruptedException()
                val n = input.read(buffer)
                if (n < 0) break
                done += n
                if (done > MOST_FILE) throw IOException("File too large")
                sum.update(buffer, 0, n)
                out.write(buffer, 0, n)
                if (total > 0) onProgress((done.toFloat() / total).coerceAtMost(1f))
            }
        }
        sum.digest().joinToString("") { "%02x".format(it) }
    }

    private fun <T> open(url: String, accept: String, block: (HttpURLConnection) -> T): T {
        check(SettingsStore.current.autoUpdate) { "The search for updates is switched off" }
        require(url.startsWith("https://"))
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 20_000
            // Android would otherwise name the phone and its system here.
            c.setRequestProperty("User-Agent", "Islet")
            c.setRequestProperty("Accept", accept)
            if (c.responseCode != 200) throw IOException("GitHub answered ${c.responseCode}")
            return block(c)
        } finally {
            c.disconnect()
        }
    }

    private const val MOST_FILE = 100L * 1024 * 1024
}

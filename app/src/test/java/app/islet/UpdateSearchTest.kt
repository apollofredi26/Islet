package app.islet

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.islet.core.Texts
import app.islet.data.IslandSettings
import app.islet.data.SettingsStore
import app.islet.update.Look
import app.islet.update.Releases
import app.islet.update.Step
import app.islet.update.Update
import app.islet.update.UpdateCenter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

/** The search for updates with made-up answers from GitHub. No test uses the internet. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-rUS")
class UpdateSearchTest {
    private val sum = "ab".repeat(32)
    private var asked = 0

    private fun release(version: String, body: String = "", draft: Boolean = false, file: String = "Islet.apk", from: String = "https://github.com/apollofredi26/Islet/releases/download/v$version/", digest: String? = "sha256:$sum") =
        """{"tag_name":"v$version","draft":$draft,"prerelease":true,"body":${org.json.JSONObject.quote(body)},"assets":[
            {"name":"Islet-Preview.mp4","state":"uploaded","size":9,"browser_download_url":"${from}Islet-Preview.mp4"},
            {"name":"$file","state":"uploaded","size":4900000,"digest":${digest?.let { "\"$it\"" }},"browser_download_url":"$from$file"}]}"""

    private fun answer(vararg releases: String) { UpdateCenter.fetch = { asked++; releases.joinToString(",", "[", "]") } }
    private fun next(version: String) = answer(release(version, "## New\n- Something"), release("0.6.5"))

    /** Lets the search on the other thread finish. */
    private fun settle(done: () -> Boolean = { true }) {
        val end = System.currentTimeMillis() + 5_000
        do { Thread.sleep(20); shadowOf(Looper.getMainLooper()).idle() } while (!done() && System.currentTimeMillis() < end)
        assertTrue("finished in time", done())
    }

    @Before fun start() {
        Texts.init(ApplicationProvider.getApplicationContext<Context>())
        UpdateCenter.switch(false)
        SettingsStore.update { IslandSettings() }
    }

    @After fun end() {
        UpdateCenter.switch(false)
        SettingsStore.update { IslandSettings() }
    }

    // ---- Versions

    @Test fun comparesNumbersNotLetters() {
        assertTrue(Releases.compare("0.10", "0.9.5") > 0)
        assertTrue(Releases.compare("0.7.5", "0.7") > 0)
        assertTrue(Releases.compare("1.0", "0.10") > 0)
        assertEquals(0, Releases.compare("0.7", "0.7.0"))
        // A name comes after the numbers in its place, but before the next version.
        assertTrue(Releases.compare("0.6.Christmas", "0.6.5") > 0)
        assertTrue(Releases.compare("0.7", "0.6.Christmas") > 0)
        assertEquals(0, Releases.compare("0.6.Christmas", "0.6.Christmas"))
    }

    @Test fun findsOnlyNewerVersionsWithTheApp() {
        fun newest(vararg r: String) = Releases.newest(r.joinToString(",", "[", "]"), "0.7", "en")?.version
        assertEquals("0.10", newest(release("0.9"), release("0.10"), release("0.8")))
        assertNull("installed already", newest(release("0.7"), release("0.6.5")))
        assertNull("not published", newest(release("0.8", draft = true)))
        assertNull("no app", newest(release("0.8", file = "Notes.txt")))
        assertNull("from somewhere else", newest(release("0.8", from = "https://example.com/")))
        assertNull("not a version", newest(release("next")))
        fun christmas(vararg r: String) = Releases.newest(r.joinToString(",", "[", "]"), "0.6.Christmas", "en")?.version
        assertEquals("0.7", christmas(release("0.6.5"), release("0.6.Christmas"), release("0.7")))
        assertNull("nothing newer than Christmas yet", christmas(release("0.6.5"), release("0.6.Christmas")))
        assertNull(Releases.newest("[${release("0.8", digest = null)}]", "0.7", "en")!!.sha256)
        assertEquals(sum, Releases.newest("[${release("0.8")}]", "0.7", "en")!!.sha256)
    }

    @Test fun collectsTheNewsOfSkippedVersions() {
        val u = Releases.newest("[${release("0.7.5", "## 🐞 Bug fixes\n- Fixed a bug where A")},${release("0.8", "## ✨ New\n- B")},${release("0.7", "## New\n- Old")}]", "0.7", "en")!!
        assertEquals("0.8", u.version)
        assertEquals(listOf("B"), u.features)
        assertEquals(listOf("Fixed a bug where A"), u.fixes)
    }

    @Test fun readsTheTextOfARelease() {
        val body = "![Banner](https://x/y.png)\r\n\r\n> [!IMPORTANT]\r\n> - not this\r\n\r\n## ✨ New\r\n\r\n<p align=\"center\">\r\n<img src=\"x\">\r\n</p>\r\n\r\n- **🎵 Song** – opens, see [here](https://x)\r\n- `Two`\r\n\r\n" +
            "## 🐞 Bug fixes\r\n\r\n- Fixed a bug where it broke\r\n\r\n## 📲 Install or update\r\n\r\n- not this either\r\n\r\n## 🔔 Never miss an update\r\n- nor this"
        val n = Releases.notes(body, "en")
        assertEquals(listOf("**🎵 Song** – opens, see here", "Two"), n.features)
        assertEquals(listOf("Fixed a bug where it broke"), n.fixes)
    }

    @Test fun usesTheHiddenTranslation() {
        val body = "## New\n- Song\n\n## Bug fixes\n- Fixed\n\n<!-- islet:de\n+ Lied\n- Behoben\n-->\n<!-- islet:zh-Hans\n+ 歌曲\n-->"
        assertEquals(listOf("Lied"), Releases.notes(body, "de").features)
        assertEquals(listOf("Behoben"), Releases.notes(body, "de").fixes)
        assertEquals(listOf("歌曲"), Releases.notes(body, "zh-Hans").features)
        assertEquals("English where nothing is translated", listOf("Song"), Releases.notes(body, "zh-Hant").features)
        assertEquals("the hidden part stays hidden", listOf("Fixed"), Releases.notes(body, "en").fixes)
    }

    // ---- When it looks and what it offers

    @Test fun offNothingIsEverAsked() {
        next("9.0")
        UpdateCenter.appOpened()
        assertNull(runBlocking { UpdateCenter.forIsland() })
        settle()
        assertEquals(0, asked)
        assertFalse(UpdateCenter.open.value)
        assertFalse("off for everyone who hasn't chosen", IslandSettings().autoUpdate)
    }

    @Test fun opensThePageAndRemembersTheAnswer() {
        next("9.0")
        UpdateCenter.switch(true)
        settle { UpdateCenter.open.value }
        assertEquals("9.0", UpdateCenter.found.value!!.version)
        assertEquals(1, asked)

        val now = System.currentTimeMillis()
        UpdateCenter.later(now)
        assertFalse(UpdateCenter.open.value)
        UpdateCenter.appOpened(); settle()
        assertFalse("put off", UpdateCenter.open.value)
        val s = SettingsStore.current
        assertFalse(UpdateCenter.wanted(s, "9.0", now + 47 * 3_600_000L))
        assertTrue("two days later", UpdateCenter.wanted(s, "9.0", now + 48 * 3_600_000L))
        assertTrue("clock set back", UpdateCenter.wanted(s, "9.0", now - 30 * 24 * 3_600_000L))
    }

    @Test fun aRefusalByAndroidStaysReadable() {
        next("9.0")
        UpdateCenter.switch(true); settle { UpdateCenter.open.value }
        UpdateCenter.finished(false)
        // Android's question closes and Islet comes to the front again.
        UpdateCenter.appOpened(); settle()
        assertEquals(Step.Failed(wrongFile = false, refused = true), UpdateCenter.step.value)
        UpdateCenter.later()
        UpdateCenter.lookNow(); settle { UpdateCenter.open.value }
        assertEquals("a new try starts clean", Step.Ready, UpdateCenter.step.value)
    }

    @Test fun aSkippedVersionStaysAwayButTheNextOneComes() {
        next("9.0")
        UpdateCenter.switch(true); settle { UpdateCenter.open.value }
        UpdateCenter.skip()
        UpdateCenter.appOpened(); settle()
        assertFalse(UpdateCenter.open.value)
        assertTrue(UpdateCenter.wanted(SettingsStore.current, "9.1", System.currentTimeMillis()))
        // By hand it can still be reached.
        UpdateCenter.lookNow(); settle { UpdateCenter.open.value }
    }

    @Test fun theIslandMentionsItOnce() {
        next("9.0")
        SettingsStore.update { it.copy(autoUpdate = true) }
        assertEquals("9.0", forIsland()?.version)
        assertNull(forIsland())
        assertEquals("one search a day", 1, asked)
        forIsland(System.currentTimeMillis() + 25 * 3_600_000L)
        assertEquals(2, asked)
    }

    private fun forIsland(now: Long = System.currentTimeMillis()): Update? {
        val answer = CoroutineScope(Dispatchers.Main.immediate).async { UpdateCenter.forIsland(now) }
        settle { answer.isCompleted }
        return runBlocking { answer.await() }
    }

    @Test fun saysSoWhenThereIsNothingOrNoConnection() {
        next("0.6.6")
        SettingsStore.update { it.copy(autoUpdate = true) }
        UpdateCenter.lookNow(); settle { UpdateCenter.look.value == Look.Newest }
        assertFalse(UpdateCenter.open.value)
        UpdateCenter.fetch = { throw IOException("offline") }
        UpdateCenter.lookNow(); settle { UpdateCenter.look.value == Look.Unreachable }
        assertFalse(UpdateCenter.open.value)
    }

    @Test fun switchedOffEverythingIsForgotten() {
        next("9.0")
        UpdateCenter.switch(true); settle { UpdateCenter.open.value }
        UpdateCenter.switch(false)
        assertFalse(UpdateCenter.open.value)
        assertNull(UpdateCenter.found.value)
    }

    // ---- The promise

    /** What the privacy page says: one file uses the internet, for one purpose, and refuses while the switch is off. */
    @Test fun onlyOnePlaceUsesTheInternet() {
        val network = Regex("java\\.net\\.|javax\\.net|HttpURLConnection|openConnection|openStream|\\bSocket\\(|WebView|DownloadManager|okhttp|ktor|ConnectivityManager\\.bind")
        val sources = File("src/main/java").walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue(sources.size > 40)
        assertEquals(listOf("Github.kt"), sources.filter { network.containsMatchIn(it.readText()) }.map { it.name })
        val github = File("src/main/java/app/islet/update/Github.kt").readText()
        assertEquals("one way out", 1, Regex("openConnection").findAll(github).count())
        assertTrue(github.substringBefore("openConnection").trimEnd().contains("check(SettingsStore.current.autoUpdate)"))
        val users = sources.filter { it.name != "Github.kt" && "Github." in it.readText().replace(Regex("(?s)/\\*\\*.*?\\*/|//[^\n]*"), "") || it.name != "Github.kt" && "Github::" in it.readText() }.map { it.name }.sorted()
        assertEquals(listOf("Installer.kt", "UpdateCenter.kt"), users)
    }
}

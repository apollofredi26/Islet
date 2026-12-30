package app.islet

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.islet.data.SettingsStore
import app.islet.ui.AppsContent
import app.islet.ui.InstalledApp
import app.islet.ui.theme.IsletTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The two buttons above the list of apps. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-rUS-w411dp-h923dp-mdpi")
class AllAtOnceTest {
    @get:Rule val rule = createComposeRule()

    @After fun tidy() = SettingsStore.update { it.copy(offApps = emptySet()) }

    @Test fun offAndOnAgain() {
        SettingsStore.update { it.copy(offApps = setOf("gone")) }
        val apps = listOf("Spotify", "Maps", "Mail").map { InstalledApp("x.$it", it) }
        rule.setContent {
            val s by SettingsStore.state.collectAsState()
            IsletTheme { AppsContent(apps, listOf("x.Maps"), s) }
        }
        rule.onNodeWithText("Turn all on").assertIsNotEnabled()
        rule.onNodeWithText("Turn all off").performClick()
        assertEquals(setOf("gone", "x.Spotify", "x.Maps", "x.Mail"), SettingsStore.current.offApps)
        rule.onNodeWithText("Turn all off").assertIsNotEnabled()
        // Only what the search has found.
        rule.onNode(hasSetTextAction()).performTextInput("ma")
        rule.onNodeWithText("Turn all on").assertIsEnabled().performClick()
        assertEquals(setOf("gone", "x.Spotify"), SettingsStore.current.offApps)
    }
}

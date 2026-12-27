package app.islet

import app.islet.ui.UpdateSheet
import app.islet.ui.WhatsNew
import app.islet.ui.WhatsNewSheet
import app.islet.update.UpdateCenter
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.islet.core.DeviceInfo
import app.islet.core.IslandHub
import app.islet.core.IslandMetrics
import app.islet.data.SettingsStore
import app.islet.overlay.IslandMotion
import app.islet.ui.Setup
import app.islet.ui.screens.ActivitiesScreen
import app.islet.ui.screens.DesignScreen
import app.islet.ui.screens.HomeScreen
import app.islet.ui.theme.IsletTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IsletTheme {
                IsletRoot()
            }
        }
    }
}

private data class Tab(@param:StringRes val label: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val tabs = listOf(
    Tab(R.string.tab_island, Icons.Rounded.PhoneIphone),
    Tab(R.string.tab_design, Icons.Rounded.Palette),
    Tab(R.string.tab_activities, Icons.Rounded.Apps),
)

@Composable
private fun IsletRoot() {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var status by remember { mutableStateOf(Setup.read(context)) }
    var device by remember { mutableStateOf(DeviceInfo.from(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        status = Setup.read(context)
        device = DeviceInfo.from(context)
        UpdateCenter.appOpened()
    }
    val running by IslandHub.accessibilityRunning.collectAsState()
    val settings by SettingsStore.state.collectAsState()
    val metrics = remember(device, settings) { IslandMetrics.compute(device, settings) }
    val motion = remember(settings.animationSpeed, settings.bounce) { IslandMotion(settings.animationSpeed, settings.bounce) }
    val bluetoothLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        status = Setup.read(context)
    }

    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        status = Setup.read(context)
        // The monitor looks again as soon as a setting changes.
        SettingsStore.update { it.copy(speed = false) }
        SettingsStore.update { it.copy(speed = status.location) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            ShortNavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                tabs.forEachIndexed { i, t ->
                    ShortNavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(t.icon, null) },
                        label = { Text(stringResource(t.label)) },
                    )
                }
            }
        },
    ) { padding ->
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                (fadeIn(tween(220, delayMillis = 60)) + scaleIn(initialScale = 0.97f, animationSpec = tween(260))) togetherWith fadeOut(tween(90))
            },
            label = "tabs",
        ) { t ->
            Box(Modifier.fillMaxSize()) {
                when (t) {
                    0 -> HomeScreen(status, running, metrics, motion, padding) { bluetoothLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT) }
                    1 -> DesignScreen(device, metrics, motion, running, padding)
                    else -> ActivitiesScreen(padding, metrics, motion, locationAllowed = status.location) {
                        locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    }
                }
            }
        }
    }
    // First what's new in this version, then what's new in the next one.
    if (status.ready) if (settings.newsSeen < WhatsNew.PAGE) WhatsNewSheet(metrics, motion) else UpdateSheet(metrics, motion)
}

package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ActiveOutput
import com.example.data.CallPhase
import com.example.data.ThemeMode
import com.example.ui.DualSpeakerViewModel
import com.example.ui.createLocalizedContext
import com.example.ui.screens.ControlScreen
import com.example.ui.screens.TestDiagnosticsScreen
import com.example.ui.theme.DualSpeakerTheme

private const val ROUTE_HOME = "home"
private const val ROUTE_TEST = "test"
private const val ACTION_OPEN_TEST = "com.example.action.OPEN_TEST"
private const val ACTION_OPEN_CLEANER = "com.example.action.OPEN_CLEANER"

private data class NavTabItem(
  val route: String,
  val labelRes: Int,
  val activeIcon: ImageVector,
  val inactiveIcon: ImageVector,
  val testTag: String
)

private val APP_TABS =
  listOf(
    NavTabItem(
      route = ROUTE_HOME,
      labelRes = R.string.nav_home,
      activeIcon = Icons.Rounded.Tune,
      inactiveIcon = Icons.Outlined.Tune,
      testTag = "nav_tab_home"
    ),
    NavTabItem(
      route = ROUTE_TEST,
      labelRes = R.string.nav_test,
      activeIcon = Icons.Rounded.GraphicEq,
      inactiveIcon = Icons.Outlined.GraphicEq,
      testTag = "nav_tab_test"
    )
  )

class MainActivity : ComponentActivity() {
  private val pendingShortcutRoute = mutableStateOf<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    pendingShortcutRoute.value = extractRouteFromIntent(intent)
    setContent {
      DualSpeakerRoot(
        shortcutRoute = pendingShortcutRoute.value,
        onShortcutConsumed = { pendingShortcutRoute.value = null },
        onKeepScreenOnChanged = { keepOn ->
          if (keepOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
          } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
          }
        }
      )
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    pendingShortcutRoute.value = extractRouteFromIntent(intent)
  }

  private fun extractRouteFromIntent(intent: Intent?): String? =
    when (intent?.action) {
      ACTION_OPEN_TEST, ACTION_OPEN_CLEANER -> ROUTE_TEST
      else -> null
    }
}

@Composable
private fun DualSpeakerRoot(
  shortcutRoute: String?,
  onShortcutConsumed: () -> Unit,
  onKeepScreenOnChanged: (Boolean) -> Unit,
  vm: DualSpeakerViewModel = viewModel()
) {
  val uiState by vm.uiState.collectAsStateWithLifecycle()
  val systemDark = isSystemInDarkTheme()
  val useDarkTheme =
    when (uiState.preferences.themeMode) {
      ThemeMode.SYSTEM -> systemDark
      ThemeMode.DARK -> true
      ThemeMode.LIGHT -> false
    }

  val shouldKeepScreenOn =
    uiState.preferences.keepScreenOnSpeakerEnabled &&
      uiState.callPhase == CallPhase.ACTIVE &&
      uiState.activeOutput == ActiveOutput.SPEAKER

  LaunchedEffect(shouldKeepScreenOn) {
    onKeepScreenOnChanged(shouldKeepScreenOn)
  }

  DualSpeakerTheme(darkTheme = useDarkTheme) {
    DualSpeakerApp(
      uiState = uiState,
      vm = vm,
      shortcutRoute = shortcutRoute,
      onShortcutConsumed = onShortcutConsumed
    )
  }
}

@Composable
private fun DualSpeakerApp(
  uiState: com.example.ui.DualSpeakerUiState,
  vm: DualSpeakerViewModel,
  shortcutRoute: String?,
  onShortcutConsumed: () -> Unit
) {
  val baseContext = LocalContext.current
  val localizedContext =
    remember(uiState.preferences.appLanguage, baseContext) {
      baseContext.createLocalizedContext(uiState.preferences.appLanguage)
    }

  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME

  LaunchedEffect(shortcutRoute) {
    if (shortcutRoute != null) {
      navController.navigate(shortcutRoute) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
      }
      onShortcutConsumed()
    }
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> vm.onForegroundStart()
        Lifecycle.Event.ON_PAUSE -> vm.onForegroundStop()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val phonePermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      vm.refreshPermissions()
    }

  val notifPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      vm.refreshPermissions()
    }

  val navigateToTab: (String) -> Unit = { route ->
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  // Only override configuration & resources so LocalContext stays the real Activity (preserves ActivityResultRegistryOwner)
  CompositionLocalProvider(
    LocalConfiguration provides localizedContext.resources.configuration,
    LocalResources provides localizedContext.resources
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val useRail = maxWidth >= 600.dp

      if (useRail) {
        Scaffold(
          containerColor = MaterialTheme.colorScheme.background,
          contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
          Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            NavigationRail(
              containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
              APP_TABS.forEach { tab ->
                val selected = currentRoute == tab.route
                NavigationRailItem(
                  selected = selected,
                  onClick = { navigateToTab(tab.route) },
                  icon = {
                    Icon(
                      imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
                      contentDescription = stringResource(tab.labelRes)
                    )
                  },
                  label = { Text(stringResource(tab.labelRes)) },
                  modifier = Modifier.testTag(tab.testTag)
                )
              }
            }
            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
              AppNavHost(
                navController = navController,
                uiState = uiState,
                vm = vm,
                onRequestPhonePermission = {
                  phonePermissionLauncher.launch(Manifest.permission.READ_PHONE_STATE)
                },
                onRequestNotifPermission = {
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                  }
                }
              )
            }
          }
        }
      } else {
        Scaffold(
          containerColor = MaterialTheme.colorScheme.background,
          contentWindowInsets = WindowInsets.safeDrawing,
          bottomBar = {
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
              windowInsets = WindowInsets.navigationBars
            ) {
              APP_TABS.forEach { tab ->
                val selected = currentRoute == tab.route
                NavigationBarItem(
                  selected = selected,
                  onClick = { navigateToTab(tab.route) },
                  icon = {
                    Icon(
                      imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
                      contentDescription = stringResource(tab.labelRes)
                    )
                  },
                  label = { Text(stringResource(tab.labelRes)) },
                  modifier = Modifier.testTag(tab.testTag)
                )
              }
            }
          }
        ) { innerPadding ->
          AppNavHost(
            navController = navController,
            uiState = uiState,
            vm = vm,
            onRequestPhonePermission = {
              phonePermissionLauncher.launch(Manifest.permission.READ_PHONE_STATE)
            },
            onRequestNotifPermission = {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
              }
            },
            modifier = Modifier.padding(innerPadding)
          )
        }
      }
    }
  }
}

@Composable
private fun AppNavHost(
  navController: androidx.navigation.NavHostController,
  uiState: com.example.ui.DualSpeakerUiState,
  vm: DualSpeakerViewModel,
  onRequestPhonePermission: () -> Unit,
  onRequestNotifPermission: () -> Unit,
  modifier: Modifier = Modifier
) {
  NavHost(
    navController = navController,
    startDestination = ROUTE_HOME,
    modifier = modifier
  ) {
    composable(ROUTE_HOME) {
      ControlScreen(
        uiState = uiState,
        onSelectLanguage = vm::setAppLanguage,
        onSelectThemeMode = vm::setThemeMode,
        onToggleMaster = vm::toggleMasterMonitor,
        onSelectMode = vm::selectRoutingMode,
        onEarpieceVolumeChange = vm::updateEarpieceVolume,
        onEarpieceMaxLimitChange = vm::updateEarpieceMaxLimit,
        onSpeakerVolumeChange = vm::updateSpeakerVolume,
        onProximityDelayChange = vm::updateProximityDelayMs,
        onQuietHoursChange = vm::setQuietHoursEnabled,
        onShiftQuietStart = vm::shiftQuietStartHour,
        onShiftQuietEnd = vm::shiftQuietEndHour,
        onFlipToSpeakerChange = vm::setFlipToSpeaker,
        onHapticOnSwitchChange = vm::setHapticOnSwitch,
        onKeepScreenOnSpeakerChange = vm::setKeepScreenOnSpeaker,
        onAutoRestoreChange = vm::setAutoRestore,
        onRespectHeadsetChange = vm::setRespectHeadset,
        onAdjustVolumeOnAnswerChange = vm::setAdjustVolumeOnAnswer,
        onRequestPhonePermission = onRequestPhonePermission,
        onRequestNotificationPermission = onRequestNotifPermission
      )
    }
    composable(ROUTE_TEST) {
      TestDiagnosticsScreen(
        uiState = uiState,
        onSelectPreset = vm::selectTonePreset,
        onStereoBalanceChange = vm::setStereoBalance,
        onClarityBoostChange = vm::setClarityBoostDb,
        onToggleChannel = vm::toggleTestChannel,
        onStopTest = vm::stopTest,
        onAllowBackgroundShareChange = vm::setAllowBackgroundAudioShare,
        onExportStereoAudio = vm::exportAndShareStereoAudio,
        onToggleCleaner = vm::toggleCleaner,
        onCleanerVibrationChange = vm::setCleanerVibration,
        onRefreshHardware = vm::refreshHardware,
        onReleaseAudioRoute = vm::releaseAudioRoute,
        onClearLogs = vm::clearLogs,
        onResetStats = vm::resetUsageStats
      )
    }
  }
}

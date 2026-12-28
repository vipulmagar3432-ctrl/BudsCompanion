package com.budscompanion.app

import android.Manifest
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.budscompanion.app.bluetooth.PermissionHelper
import com.budscompanion.app.data.ConnectionStatus
import com.budscompanion.app.ui.MainViewModel
import com.budscompanion.app.ui.components.ConnectionPopupDialog
import com.budscompanion.app.ui.components.DeviceScanSheet
import com.budscompanion.app.ui.components.FeatureSearchDialog
import com.budscompanion.app.ui.components.GattInspectorSheet
import com.budscompanion.app.ui.components.SearchTarget
import com.budscompanion.app.ui.components.WearableSwitcherSheet
import com.budscompanion.app.ui.screens.DashboardScreen
import com.budscompanion.app.ui.screens.EarbudsSettingsScreen
import com.budscompanion.app.ui.screens.EqualizerScreen
import com.budscompanion.app.ui.screens.FindMyBudsScreen
import com.budscompanion.app.ui.screens.TipsScreen
import com.budscompanion.app.ui.screens.TouchControlsScreen
import com.budscompanion.app.ui.theme.BudsCompanionTheme
import com.budscompanion.app.ui.theme.OneUiBlack

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handlePopupIntent(intent)

        setContent {
            BudsCompanionTheme {
                BudsCompanionApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handlePopupIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
    }

    private fun handlePopupIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(BudsApplication.EXTRA_SHOW_POPUP, false) == true) {
            viewModel.triggerPopupFromIntent()
        }
    }
}

private object Routes {
    const val DASHBOARD = "dashboard"
    const val EQUALIZER = "equalizer"
    const val TOUCH = "touch"
    const val FIND = "find"
    const val SETTINGS = "settings"
    const val TIPS = "tips"
}

@Composable
private fun BudsCompanionApp(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissions()
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshPermissions()
        if (granted) {
            viewModel.toggleAmbientPassThrough()
        }
    }

    // Prompt once at launch if Android 12+ Bluetooth permissions are not yet granted
    LaunchedEffect(Unit) {
        if (!state.permissions.bluetoothReady) {
            permissionLauncher.launch(PermissionHelper.requiredPermissions())
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OneUiBlack)
            .safeDrawingPadding()
    ) {
        NavHost(
            navController = navController,
            startDestination = Routes.DASHBOARD
        ) {
            composable(Routes.DASHBOARD) {
                DashboardScreen(
                    state = state,
                    onRequestPermissions = {
                        permissionLauncher.launch(PermissionHelper.requiredPermissions())
                    },
                    onOpenSearch = { viewModel.setSearchDialogVisible(true) },
                    onOpenSwitcherSheet = { viewModel.setWearableSwitcherVisible(true) },
                    onSelectNoiseMode = { viewModel.setNoiseMode(it) },
                    onAmbientLevelChange = { viewModel.setAmbientLevel(it) },
                    onToggleAmbientPassThrough = {
                        if (!state.ambientPassThroughActive && !state.permissions.recordAudio) {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            viewModel.toggleAmbientPassThrough()
                        }
                    },
                    onOpenGattInspector = { viewModel.setGattInspectorVisible(true) },
                    onToggleVoiceDetect = { viewModel.setVoiceDetectEnabled(it) },
                    onToggleTouchControls = { viewModel.setTouchMappingEnabled(it) },
                    onOpenTouchControls = { navController.navigate(Routes.TOUCH) },
                    onOpenEarbudsSettings = { navController.navigate(Routes.SETTINGS) },
                    onOpenFindMyBuds = { navController.navigate(Routes.FIND) },
                    onOpenTips = { navController.navigate(Routes.TIPS) },
                    onDismissBanner = { viewModel.clearBanner() }
                )
            }

            composable(Routes.SETTINGS) {
                EarbudsSettingsScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onOpenEqualizer = { navController.navigate(Routes.EQUALIZER) },
                    onOpenDeviceScanner = { viewModel.setDeviceScanSheetVisible(true) },
                    onOpenGattInspector = { viewModel.setGattInspectorVisible(true) },
                    onRefreshBattery = { viewModel.refreshBatteryAndGatt() },
                    onSelectColorTheme = { viewModel.setBudColorTheme(it) },
                    onToggleAutoPopup = { viewModel.setAutoPopupEnabled(it) },
                    onToggleSampleMode = { viewModel.setSamplePreviewMode(it) },
                    onToggleAdvScan = { viewModel.togglePassiveAdvScan() },
                    onClearAdvLogs = { viewModel.clearAdvLogs() },
                    onSetManualCaseBattery = { pct, chg -> viewModel.setManualCaseBattery(pct, chg) },
                    onPreviewPopup = { viewModel.openPopupPreview() }
                )
            }

            composable(Routes.TIPS) {
                TipsScreen(onBack = { navController.popBackStack() })
            }

            composable(Routes.EQUALIZER) {
                EqualizerScreen(
                    eqState = state.equalizer,
                    formatDb = { viewModel.equalizerManager.formattedDb(it) },
                    onBack = { navController.popBackStack() },
                    onToggleEnabled = { viewModel.setEqEnabled(it) },
                    onReattach = { viewModel.reattachEqualizer() },
                    onSelectPreset = { viewModel.selectEqPreset(it) },
                    onBandLevelChange = { idx, level -> viewModel.setEqBandLevel(idx, level) },
                    onBassBoostChange = { viewModel.setBassBoost(it) }
                )
            }

            composable(Routes.TOUCH) {
                TouchControlsScreen(
                    config = state.touchConfig,
                    serviceRunning = state.touchServiceRunning,
                    logs = state.touchLogs,
                    onBack = { navController.popBackStack() },
                    onToggleEnabled = { viewModel.setTouchMappingEnabled(it) },
                    onToggleService = { viewModel.toggleTouchMapperService() },
                    onUpdateAction = { gesture, action -> viewModel.updateTouchAction(gesture, action) },
                    onSimulateGesture = { viewModel.simulateTouchGesture(it) }
                )
            }

            composable(Routes.FIND) {
                FindMyBudsScreen(
                    deviceName = state.activeDeviceName,
                    lastLocation = state.lastLocation,
                    isRinging = state.isRinging,
                    bluetoothOutputActive = state.bluetoothOutputActive,
                    activeOutputName = state.activeAudioOutputName,
                    onBack = { navController.popBackStack() },
                    onToggleRing = { viewModel.toggleRingEarbuds() },
                    onSaveLocationNow = { viewModel.saveCurrentLocationNow() },
                    onRefreshAudioRoute = { viewModel.refreshAudioRoute() }
                )
            }
        }

        if (state.showWearableSwitcherSheet) {
            WearableSwitcherSheet(
                activeDeviceName = state.activeDeviceName,
                activeDeviceAddress = state.activeDeviceAddress,
                connectionStatus = state.connectionStatus,
                pairedDevices = state.pairedDevices,
                samplePreviewMode = state.samplePreviewMode,
                autoPopupEnabled = state.autoPopupEnabled,
                onDismiss = { viewModel.setWearableSwitcherVisible(false) },
                onAddDeviceClick = { viewModel.setDeviceScanSheetVisible(true) },
                onSelectDevice = { viewModel.pairOrConnect(it) },
                onPreviewPopup = { viewModel.openPopupPreview() },
                onRefreshBattery = { viewModel.refreshBatteryAndGatt() },
                onOpenGattInspector = { viewModel.setGattInspectorVisible(true) },
                onToggleSampleMode = { viewModel.setSamplePreviewMode(it) },
                onToggleAutoPopup = { viewModel.setAutoPopupEnabled(it) }
            )
        }

        if (state.showSearchDialog) {
            FeatureSearchDialog(
                onDismiss = { viewModel.setSearchDialogVisible(false) },
                onSelect = { target ->
                    when (target) {
                        SearchTarget.NOISE_CONTROLS, SearchTarget.VOICE_DETECT -> {
                            navController.popBackStack(Routes.DASHBOARD, inclusive = false)
                        }
                        SearchTarget.TOUCH_CONTROLS -> navController.navigate(Routes.TOUCH)
                        SearchTarget.EQUALIZER -> navController.navigate(Routes.EQUALIZER)
                        SearchTarget.EARBUDS_SETTINGS -> navController.navigate(Routes.SETTINGS)
                        SearchTarget.FIND_MY_EARBUDS -> navController.navigate(Routes.FIND)
                        SearchTarget.TIPS_AND_MANUAL -> navController.navigate(Routes.TIPS)
                        SearchTarget.DEVICE_SCANNER -> viewModel.setDeviceScanSheetVisible(true)
                        SearchTarget.GATT_INSPECTOR -> viewModel.setGattInspectorVisible(true)
                    }
                }
            )
        }

        if (state.showConnectionPopup) {
            ConnectionPopupDialog(
                deviceName = state.activeDeviceName,
                battery = state.battery,
                colorTheme = state.budColorTheme,
                isConnected = state.connectionStatus == ConnectionStatus.CONNECTED,
                onDismiss = { viewModel.dismissConnectionPopup() },
                onOpenControls = { viewModel.dismissConnectionPopup() }
            )
        }

        if (state.showDeviceScanSheet) {
            DeviceScanSheet(
                isScanning = state.isScanning,
                pairedDevices = state.pairedDevices,
                scannedDevices = state.scannedDevices,
                activeAddress = state.activeDeviceAddress,
                samplePreviewMode = state.samplePreviewMode,
                autoPopupEnabled = state.autoPopupEnabled,
                onDismiss = { viewModel.setDeviceScanSheetVisible(false) },
                onStartScan = { viewModel.startScan() },
                onStopScan = { viewModel.stopScan() },
                onDeviceSelected = { viewModel.pairOrConnect(it) },
                onToggleSampleMode = { viewModel.setSamplePreviewMode(it) },
                onToggleAutoPopup = { viewModel.setAutoPopupEnabled(it) },
                onPreviewPopup = {
                    viewModel.setDeviceScanSheetVisible(false)
                    viewModel.openPopupPreview()
                }
            )
        }

        if (state.showGattInspectorSheet) {
            GattInspectorSheet(
                gattConnected = state.gattConnected,
                services = state.gattServices,
                classicSdpUuids = state.classicSdpUuids,
                logs = state.gattLogs,
                onDismiss = { viewModel.setGattInspectorVisible(false) },
                onRefresh = { viewModel.refreshBatteryAndGatt() },
                onReadCharacteristic = { svc, ch -> viewModel.readGattCharacteristic(svc, ch) },
                onToggleNotify = { svc, ch, en -> viewModel.toggleGattNotify(svc, ch, en) },
                onWriteHex = { svc, ch, hex, nr -> viewModel.writeGattHex(svc, ch, hex, nr) },
                onClearLogs = { viewModel.clearGattLogs() }
            )
        }
    }
}

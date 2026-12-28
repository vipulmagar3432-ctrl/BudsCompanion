package com.budscompanion.app.ui

import android.app.Application
import android.bluetooth.BluetoothDevice
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.budscompanion.app.BudsApplication
import com.budscompanion.app.audio.AmbientPassThroughManager
import com.budscompanion.app.audio.AudioEqualizerManager
import com.budscompanion.app.audio.FindEarbudsManager
import com.budscompanion.app.bluetooth.BluetoothController
import com.budscompanion.app.bluetooth.PermissionHelper
import com.budscompanion.app.data.BatteryState
import com.budscompanion.app.data.BleAdvLogEntry
import com.budscompanion.app.data.BudColorTheme
import com.budscompanion.app.data.ConnectionStatus
import com.budscompanion.app.data.DiscoveredDevice
import com.budscompanion.app.data.EqPreset
import com.budscompanion.app.data.EqualizerState
import com.budscompanion.app.data.GattLogEntry
import com.budscompanion.app.data.GattServiceInfo
import com.budscompanion.app.data.LastKnownLocation
import com.budscompanion.app.data.NoiseControlMode
import com.budscompanion.app.data.NoiseControlSupport
import com.budscompanion.app.data.PermissionStatus
import com.budscompanion.app.data.TouchAction
import com.budscompanion.app.data.TouchEventLog
import com.budscompanion.app.data.TouchGesture
import com.budscompanion.app.data.TouchMappingConfig
import com.budscompanion.app.location.LocationTracker
import com.budscompanion.app.media.TouchMapperService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BudsUiState(
    val permissions: PermissionStatus = PermissionStatus(),
    val isBluetoothEnabled: Boolean = false,
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val activeDeviceName: String = "Galaxy Buds2 Pro",
    val activeDeviceAddress: String? = null,
    val battery: BatteryState = BatteryState(),
    val isScanning: Boolean = false,
    val pairedDevices: List<DiscoveredDevice> = emptyList(),
    val scannedDevices: List<DiscoveredDevice> = emptyList(),
    val gattServices: List<GattServiceInfo> = emptyList(),
    val gattConnected: Boolean = false,
    val gattLogs: List<GattLogEntry> = emptyList(),
    val classicSdpUuids: List<String> = emptyList(),
    val isAdvScanning: Boolean = false,
    val advLogs: List<BleAdvLogEntry> = emptyList(),
    val noiseMode: NoiseControlMode = NoiseControlMode.OFF,
    val ambientLevel: Int = 60,
    val ambientPassThroughActive: Boolean = false,
    val voiceDetectEnabled: Boolean = false,
    val noiseSupport: NoiseControlSupport = NoiseControlSupport.UNKNOWN,
    val equalizer: EqualizerState = EqualizerState(),
    val touchConfig: TouchMappingConfig = TouchMappingConfig(),
    val touchServiceRunning: Boolean = false,
    val touchLogs: List<TouchEventLog> = emptyList(),
    val lastLocation: LastKnownLocation? = null,
    val isRinging: Boolean = false,
    val bluetoothOutputActive: Boolean = false,
    val activeAudioOutputName: String = "Phone Speaker",
    val budColorTheme: BudColorTheme = BudColorTheme.GRAPHITE,
    val autoPopupEnabled: Boolean = true,
    val samplePreviewMode: Boolean = false,
    val showConnectionPopup: Boolean = false,
    val showDeviceScanSheet: Boolean = false,
    val showGattInspectorSheet: Boolean = false,
    val showWearableSwitcherSheet: Boolean = false,
    val showSearchDialog: Boolean = false,
    val statusBanner: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as BudsApplication
    private val prefs = app.preferences

    val bluetoothController = BluetoothController(application)
    val equalizerManager = AudioEqualizerManager()
    val findEarbudsManager = FindEarbudsManager(application)
    val ambientPassThroughManager = AmbientPassThroughManager(application)
    private val locationTracker = LocationTracker(application)

    private val _permissions = MutableStateFlow(PermissionHelper.status(application))
    private val _showConnectionPopup = MutableStateFlow(false)
    private val _showDeviceScanSheet = MutableStateFlow(false)
    private val _showGattInspectorSheet = MutableStateFlow(false)
    private val _showWearableSwitcherSheet = MutableStateFlow(false)
    private val _showSearchDialog = MutableStateFlow(false)
    private val _touchLogs = MutableStateFlow<List<TouchEventLog>>(emptyList())
    private val _manualNotice = MutableStateFlow<String?>(null)

    private val _budColorTheme = MutableStateFlow(BudColorTheme.GRAPHITE)
    private val _autoPopupEnabled = MutableStateFlow(true)
    private val _samplePreviewMode = MutableStateFlow(false)
    private val _noiseMode = MutableStateFlow(NoiseControlMode.OFF)
    private val _ambientLevel = MutableStateFlow(60)
    private val _voiceDetectEnabled = MutableStateFlow(false)
    private val _touchConfig = MutableStateFlow(TouchMappingConfig())
    private val _lastLocation = MutableStateFlow<LastKnownLocation?>(null)
    private val _lastSavedName = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            // Hydrate saved preferences once before initializing audio effects
            val eqOn = prefs.eqEnabled.first()
            val eqPreset = prefs.eqPreset.first()
            val eqBands = prefs.eqBandLevels.first()
            val eqBass = prefs.eqBassBoost.first()
            equalizerManager.initialize(eqOn, eqPreset, eqBands, eqBass)

            _budColorTheme.value = prefs.budColorTheme.first()
            _autoPopupEnabled.value = prefs.autoPopupEnabled.first()
            _samplePreviewMode.value = prefs.samplePreviewMode.first()
            _noiseMode.value = prefs.noiseMode.first()
            _ambientLevel.value = prefs.ambientLevel.first()
            _voiceDetectEnabled.value = prefs.voiceDetectEnabled.first()
            _touchConfig.value = prefs.touchConfig.first()
            _lastLocation.value = prefs.lastLocation.first()
            _lastSavedName.value = prefs.lastDeviceName.first()
        }

        // Observe preference flows continuously
        viewModelScope.launch { prefs.budColorTheme.collectLatest { _budColorTheme.value = it } }
        viewModelScope.launch { prefs.autoPopupEnabled.collectLatest { _autoPopupEnabled.value = it } }
        viewModelScope.launch { prefs.samplePreviewMode.collectLatest { _samplePreviewMode.value = it } }
        viewModelScope.launch { prefs.noiseMode.collectLatest { _noiseMode.value = it } }
        viewModelScope.launch { prefs.ambientLevel.collectLatest { _ambientLevel.value = it } }
        viewModelScope.launch { prefs.voiceDetectEnabled.collectLatest { _voiceDetectEnabled.value = it } }
        viewModelScope.launch { prefs.touchConfig.collectLatest { _touchConfig.value = it } }
        viewModelScope.launch { prefs.lastLocation.collectLatest { _lastLocation.value = it } }

        // Listen for global Bluetooth broadcasts forwarded by BluetoothConnectionReceiver
        viewModelScope.launch {
            app.btEvents.collectLatest { event ->
                when (event.action) {
                    BluetoothDevice.ACTION_ACL_CONNECTED -> {
                        bluetoothController.onExternalConnectionEvent(
                            address = event.deviceAddress,
                            name = event.deviceName,
                            connected = true
                        )
                        if (event.deviceAddress != null && event.deviceName != null) {
                            prefs.saveLastDevice(event.deviceAddress, event.deviceName)
                        }
                        if (_autoPopupEnabled.value) {
                            _showConnectionPopup.value = true
                        }
                        findEarbudsManager.refreshAudioRoute()
                    }
                    BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                        bluetoothController.onExternalConnectionEvent(
                            address = event.deviceAddress,
                            name = event.deviceName,
                            connected = false
                        )
                        ambientPassThroughManager.stop()
                        findEarbudsManager.refreshAudioRoute()
                    }
                    "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED" -> {
                        event.batteryLevel?.let {
                            bluetoothController.onExternalBatteryBroadcast(event.deviceAddress, it)
                        }
                    }
                }
            }
        }

        // Listen for live popup triggers from in-app connects
        viewModelScope.launch {
            bluetoothController.autoPopupTrigger.collectLatest { device ->
                if (device != null) {
                    prefs.saveLastDevice(device.address, device.name)
                    if (_autoPopupEnabled.value) {
                        _showConnectionPopup.value = true
                    }
                    bluetoothController.consumeAutoPopupTrigger()
                }
            }
        }

        // Sync live battery & device name into BudsApplication so PopupOverlayService stays identical
        viewModelScope.launch {
            bluetoothController.batteryState.collectLatest { battery ->
                app.updateLiveBattery(battery)
            }
        }
        viewModelScope.launch {
            combine(bluetoothController.connectedDevice, bluetoothController.connectionStatus, _lastSavedName) { dev, status, saved ->
                Triple(dev?.name ?: saved ?: "Galaxy Buds2 Pro", status == ConnectionStatus.CONNECTED, dev)
            }.collectLatest { (name, connected, _) ->
                app.updateLiveDevice(name, connected)
            }
        }

        // Listen for touch mapper events
        viewModelScope.launch {
            app.touchEvents.collectLatest { log ->
                _touchLogs.value = (listOf(log) + _touchLogs.value).take(8)
            }
        }

        bluetoothController.start()
        findEarbudsManager.refreshAudioRoute()
    }

    private val bluetoothGroupFlow = combine(
        bluetoothController.isBluetoothEnabled,
        bluetoothController.connectionStatus,
        bluetoothController.connectedDevice,
        bluetoothController.batteryState,
        bluetoothController.isScanning
    ) { enabled, status, device, battery, scanning ->
        BluetoothGroup(enabled, status, device, battery, scanning)
    }

    private val scanGattGroupFlow = combine(
        bluetoothController.pairedDevices,
        bluetoothController.scannedDevices,
        bluetoothController.gattServices,
        bluetoothController.noiseSupport,
        bluetoothController.statusMessage
    ) { paired, scanned, gatt, noiseSupport, btMsg ->
        ScanGattGroup(paired, scanned, gatt, noiseSupport, btMsg)
    }

    private val settingsGroupFlow = combine(
        _budColorTheme,
        _autoPopupEnabled,
        _samplePreviewMode,
        _noiseMode,
        combine(_ambientLevel, _voiceDetectEnabled) { ambient, voice -> ambient to voice }
    ) { color, autoPop, sample, noiseMode, ambientAndVoice ->
        SettingsGroup(color, autoPop, sample, noiseMode, ambientAndVoice.first, ambientAndVoice.second)
    }

    private val dialogGroupFlow = combine(
        _showConnectionPopup,
        _showDeviceScanSheet,
        _showGattInspectorSheet,
        combine(_showWearableSwitcherSheet, _showSearchDialog) { switcher, search -> switcher to search },
        combine(_touchLogs, _manualNotice) { logs, notice -> logs to notice }
    ) { pop, scanSheet, gattSheet, switcherAndSearch, logsAndNotice ->
        DialogGroup(
            pop,
            scanSheet,
            gattSheet,
            switcherAndSearch.first,
            switcherAndSearch.second,
            logsAndNotice.first,
            logsAndNotice.second
        )
    }

    private val findGroupFlow = combine(
        _lastLocation,
        findEarbudsManager.isRinging,
        findEarbudsManager.bluetoothOutputActive,
        findEarbudsManager.activeOutputName,
        app.touchServiceRunning
    ) { loc, ringing, btOut, outName, touchRunning ->
        FindGroup(loc, ringing, btOut, outName, touchRunning)
    }

    private val advProbeFlow = combine(
        bluetoothController.isAdvScanning,
        bluetoothController.advLogs
    ) { scanning, logs -> scanning to logs }

    private val gattDiagnosticsFlow = combine(
        bluetoothController.gattConnected,
        bluetoothController.gattLogs,
        bluetoothController.classicSdpUuids,
        combine(ambientPassThroughManager.isActive, ambientPassThroughManager.statusMessage) { active, msg -> active to msg },
        advProbeFlow
    ) { gattConn, gattLogs, sdpUuids, passPair, advPair ->
        GattDiagnosticsGroup(
            gattConnected = gattConn,
            gattLogs = gattLogs,
            classicSdpUuids = sdpUuids,
            ambientPassThroughActive = passPair.first,
            ambientStatusMessage = passPair.second,
            isAdvScanning = advPair.first,
            advLogs = advPair.second
        )
    }

    val uiState: StateFlow<BudsUiState> = combine(
        _permissions,
        bluetoothGroupFlow,
        combine(scanGattGroupFlow, gattDiagnosticsFlow) { scanGatt, diag -> scanGatt to diag },
        combine(equalizerManager.state, _touchConfig, settingsGroupFlow) { eq, touch, settings ->
            Triple(eq, touch, settings)
        },
        combine(dialogGroupFlow, findGroupFlow, _lastSavedName) { dialogs, find, savedName ->
            Triple(dialogs, find, savedName)
        }
    ) { perms, bt, scanGattAndDiag, audioAndSettings, dialogsAndFind ->
        val (scanGatt, diag) = scanGattAndDiag
        val (eq, touch, settings) = audioAndSettings
        val (dialogs, find, savedName) = dialogsAndFind

        val effectiveConnected = bt.device != null
        val effectiveStatus = bt.status

        // Never show hardcoded mock battery percentages — only real BLE GATT or Classic BT readings
        val effectiveBattery = bt.battery

        val effectiveName = bt.device?.name
            ?: savedName
            ?: "Galaxy Buds2 Pro"

        val effectiveNoiseSupport = when {
            scanGatt.noiseSupport != NoiseControlSupport.UNKNOWN -> scanGatt.noiseSupport
            effectiveConnected -> NoiseControlSupport.UNSUPPORTED_GENERIC_HARDWARE
            else -> NoiseControlSupport.UNKNOWN
        }

        BudsUiState(
            permissions = perms,
            isBluetoothEnabled = bt.isBluetoothEnabled,
            connectionStatus = effectiveStatus,
            activeDeviceName = effectiveName,
            activeDeviceAddress = bt.device?.address,
            battery = effectiveBattery,
            isScanning = bt.isScanning,
            pairedDevices = scanGatt.pairedDevices,
            scannedDevices = scanGatt.scannedDevices,
            gattServices = scanGatt.gattServices,
            gattConnected = diag.gattConnected,
            gattLogs = diag.gattLogs,
            classicSdpUuids = diag.classicSdpUuids,
            isAdvScanning = diag.isAdvScanning,
            advLogs = diag.advLogs,
            noiseMode = settings.noiseMode,
            ambientLevel = settings.ambientLevel,
            ambientPassThroughActive = diag.ambientPassThroughActive,
            voiceDetectEnabled = settings.voiceDetectEnabled,
            noiseSupport = effectiveNoiseSupport,
            equalizer = eq,
            touchConfig = touch,
            touchServiceRunning = find.touchServiceRunning,
            touchLogs = dialogs.touchLogs,
            lastLocation = find.lastLocation,
            isRinging = find.isRinging,
            bluetoothOutputActive = find.bluetoothOutputActive,
            activeAudioOutputName = find.activeAudioOutputName,
            budColorTheme = settings.budColorTheme,
            autoPopupEnabled = settings.autoPopupEnabled,
            samplePreviewMode = settings.samplePreviewMode,
            showConnectionPopup = dialogs.showConnectionPopup,
            showDeviceScanSheet = dialogs.showDeviceScanSheet,
            showGattInspectorSheet = dialogs.showGattInspectorSheet,
            showWearableSwitcherSheet = dialogs.showWearableSwitcherSheet,
            showSearchDialog = dialogs.showSearchDialog,
            statusBanner = dialogs.manualNotice ?: diag.ambientStatusMessage ?: scanGatt.btMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BudsUiState()
    )

    fun refreshPermissions() {
        _permissions.value = PermissionHelper.status(app)
        if (_permissions.value.bluetoothReady) {
            bluetoothController.refreshPairedDevices()
            bluetoothController.checkCurrentlyConnectedAudioDevice()
        }
        findEarbudsManager.refreshAudioRoute()
    }

    fun triggerPopupFromIntent() {
        _showConnectionPopup.value = true
    }

    fun dismissConnectionPopup() {
        _showConnectionPopup.value = false
    }

    fun openPopupPreview() {
        _showConnectionPopup.value = true
    }

    fun setDeviceScanSheetVisible(visible: Boolean) {
        _showDeviceScanSheet.value = visible
        if (visible) {
            refreshPermissions()
            if (_permissions.value.bluetoothReady) {
                bluetoothController.refreshPairedDevices()
                bluetoothController.startScan()
            }
        } else {
            bluetoothController.stopScan()
        }
    }

    fun setGattInspectorVisible(visible: Boolean) {
        _showGattInspectorSheet.value = visible
    }

    fun setWearableSwitcherVisible(visible: Boolean) {
        _showWearableSwitcherSheet.value = visible
        if (visible && _permissions.value.bluetoothReady) {
            bluetoothController.refreshPairedDevices()
        }
    }

    fun setSearchDialogVisible(visible: Boolean) {
        _showSearchDialog.value = visible
    }

    fun setVoiceDetectEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.saveVoiceDetectEnabled(enabled) }
        if (enabled) {
            _manualNotice.value = "Voice detect toggled on. Note: Generic earbuds don't expose hardware voice-detect firmware; use ANC/Ambient toggle directly if needed."
        }
    }

    fun startScan() = bluetoothController.startScan()
    fun stopScan() = bluetoothController.stopScan()

    fun pairOrConnect(device: DiscoveredDevice) {
        bluetoothController.pairOrConnect(device)
        viewModelScope.launch {
            prefs.saveLastDevice(device.address, device.name)
            _lastSavedName.value = device.name
        }
        _showDeviceScanSheet.value = false
    }

    fun refreshBatteryAndGatt() {
        bluetoothController.refreshBatteryAndGatt()
        findEarbudsManager.refreshAudioRoute()
        _manualNotice.value = "Probed Bluetooth metadata & BLE GATT Battery Service."
    }

    fun setBudColorTheme(theme: BudColorTheme) {
        viewModelScope.launch { prefs.saveBudColorTheme(theme) }
    }

    fun setAutoPopupEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.saveAutoPopupEnabled(enabled) }
    }

    fun setSamplePreviewMode(enabled: Boolean) {
        viewModelScope.launch { prefs.saveSamplePreviewMode(enabled) }
    }

    fun setNoiseMode(mode: NoiseControlMode) {
        viewModelScope.launch {
            prefs.saveNoiseSettings(mode, _ambientLevel.value)
        }
        if (mode != NoiseControlMode.AMBIENT && ambientPassThroughManager.isActive.value) {
            ambientPassThroughManager.stop()
        }
    }

    fun setAmbientLevel(level: Int) {
        ambientPassThroughManager.setLevel(level)
        viewModelScope.launch {
            prefs.saveNoiseSettings(_noiseMode.value, level)
        }
    }

    fun toggleAmbientPassThrough() {
        if (ambientPassThroughManager.isActive.value) {
            ambientPassThroughManager.stop()
        } else {
            val started = ambientPassThroughManager.start(_ambientLevel.value)
            if (started) {
                viewModelScope.launch { prefs.saveNoiseSettings(NoiseControlMode.AMBIENT, _ambientLevel.value) }
            }
        }
    }

    fun readGattCharacteristic(serviceUuid: String, charUuid: String) {
        bluetoothController.readGattCharacteristic(serviceUuid, charUuid)
    }

    fun toggleGattNotify(serviceUuid: String, charUuid: String, enable: Boolean) {
        bluetoothController.toggleGattNotify(serviceUuid, charUuid, enable)
    }

    fun writeGattHex(serviceUuid: String, charUuid: String, hex: String, withoutResponse: Boolean) {
        bluetoothController.writeGattHex(serviceUuid, charUuid, hex, withoutResponse)
    }

    fun clearGattLogs() {
        bluetoothController.clearGattLogs()
    }

    fun togglePassiveAdvScan() {
        if (bluetoothController.isAdvScanning.value) {
            bluetoothController.stopPassiveAdvScan()
        } else {
            bluetoothController.startPassiveAdvScan()
        }
    }

    fun clearAdvLogs() {
        bluetoothController.clearAdvLogs()
    }

    fun setManualCaseBattery(percent: Int?, charging: Boolean) {
        bluetoothController.setManualCaseBattery(percent, charging)
    }

    fun reattachEqualizer() {
        equalizerManager.reattach()
        _manualNotice.value = if (equalizerManager.state.value.isAvailable) {
            "Equalizer re-attached to global audio output."
        } else {
            "Equalizer still restricted. Play audio or disable Dolby Atmos, then retry."
        }
    }

    fun setEqEnabled(enabled: Boolean) {
        equalizerManager.setEnabled(enabled)
        persistEq()
    }

    fun selectEqPreset(preset: EqPreset) {
        equalizerManager.selectPreset(preset)
        persistEq()
    }

    fun setEqBandLevel(index: Int, normalized: Float) {
        equalizerManager.setBandLevel(index, normalized)
        persistEq()
    }

    fun setBassBoost(strength: Int) {
        equalizerManager.setBassBoost(strength)
        persistEq()
    }

    fun setTouchMappingEnabled(enabled: Boolean) {
        val updated = _touchConfig.value.copy(enabled = enabled)
        viewModelScope.launch { prefs.saveTouchConfig(updated) }
        if (enabled && !app.touchServiceRunning.value) {
            TouchMapperService.start(app)
        } else if (!enabled && app.touchServiceRunning.value) {
            TouchMapperService.stop(app)
        }
    }

    fun updateTouchAction(gesture: TouchGesture, action: TouchAction) {
        val updated = _touchConfig.value.withMapping(gesture, action)
        viewModelScope.launch { prefs.saveTouchConfig(updated) }
    }

    fun toggleTouchMapperService() {
        if (app.touchServiceRunning.value) {
            TouchMapperService.stop(app)
        } else {
            TouchMapperService.start(app)
        }
    }

    fun simulateTouchGesture(gesture: TouchGesture) {
        if (!app.touchServiceRunning.value) {
            TouchMapperService.start(app)
        }
        TouchMapperService.simulateGesture(app, gesture)
    }

    fun toggleRingEarbuds(autoBoostVolume: Boolean = true) {
        if (findEarbudsManager.isRinging.value) {
            findEarbudsManager.stopRinging()
        } else {
            findEarbudsManager.startRinging(autoBoostVolume)
        }
    }

    fun refreshAudioRoute() {
        findEarbudsManager.refreshAudioRoute()
    }

    fun saveCurrentLocationNow() {
        viewModelScope.launch {
            val loc = locationTracker.captureCurrentLocation(uiState.value.activeDeviceName)
            if (loc != null) {
                prefs.saveLastLocation(loc)
                _manualNotice.value = "Saved current location for Find My Earbuds."
            } else {
                _manualNotice.value = "Grant Location permission and enable GPS to save your location."
            }
        }
    }

    fun clearBanner() {
        _manualNotice.value = null
        ambientPassThroughManager.clearStatus()
        bluetoothController.clearStatusMessage()
    }

    private fun persistEq() {
        val eq = equalizerManager.state.value
        viewModelScope.launch {
            prefs.saveEqSettings(
                enabled = eq.isEnabled,
                preset = eq.preset,
                bands = eq.bands.map { it.normalizedLevel },
                bassBoost = eq.bassBoostStrength
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        bluetoothController.stop()
        equalizerManager.release()
        findEarbudsManager.release()
        ambientPassThroughManager.release()
    }

    private data class BluetoothGroup(
        val isBluetoothEnabled: Boolean,
        val status: ConnectionStatus,
        val device: DiscoveredDevice?,
        val battery: BatteryState,
        val isScanning: Boolean
    )

    private data class ScanGattGroup(
        val pairedDevices: List<DiscoveredDevice>,
        val scannedDevices: List<DiscoveredDevice>,
        val gattServices: List<GattServiceInfo>,
        val noiseSupport: NoiseControlSupport,
        val btMessage: String?
    )

    private data class SettingsGroup(
        val budColorTheme: BudColorTheme,
        val autoPopupEnabled: Boolean,
        val samplePreviewMode: Boolean,
        val noiseMode: NoiseControlMode,
        val ambientLevel: Int,
        val voiceDetectEnabled: Boolean
    )

    private data class DialogGroup(
        val showConnectionPopup: Boolean,
        val showDeviceScanSheet: Boolean,
        val showGattInspectorSheet: Boolean,
        val showWearableSwitcherSheet: Boolean,
        val showSearchDialog: Boolean,
        val touchLogs: List<TouchEventLog>,
        val manualNotice: String?
    )

    private data class FindGroup(
        val lastLocation: LastKnownLocation?,
        val isRinging: Boolean,
        val bluetoothOutputActive: Boolean,
        val activeAudioOutputName: String,
        val touchServiceRunning: Boolean
    )

    private data class GattDiagnosticsGroup(
        val gattConnected: Boolean,
        val gattLogs: List<GattLogEntry>,
        val classicSdpUuids: List<String>,
        val ambientPassThroughActive: Boolean,
        val ambientStatusMessage: String?,
        val isAdvScanning: Boolean,
        val advLogs: List<BleAdvLogEntry>
    )
}

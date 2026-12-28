package com.budscompanion.app.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import com.budscompanion.app.data.BatterySource
import com.budscompanion.app.data.BatteryState
import com.budscompanion.app.data.ConnectionStatus
import com.budscompanion.app.data.DiscoveredDevice
import com.budscompanion.app.data.GattLogEntry
import com.budscompanion.app.data.GattServiceInfo
import com.budscompanion.app.data.NoiseControlSupport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates Classic Bluetooth discovery, BLE scanning, paired device listing,
 * A2DP/HFP active connection tracking, metadata/broadcast battery fallbacks, and GATT probing.
 */
@SuppressLint("MissingPermission")
class BluetoothController(
    private val context: Context
) {
    private val bluetoothManager = context.getSystemService(BluetoothManager::class.java)
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val _isBluetoothEnabled = MutableStateFlow(adapter?.isEnabled == true)
    val isBluetoothEnabled: StateFlow<Boolean> = _isBluetoothEnabled.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _pairedDevices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val pairedDevices: StateFlow<List<DiscoveredDevice>> = _pairedDevices.asStateFlow()

    private val _scannedDevices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val scannedDevices: StateFlow<List<DiscoveredDevice>> = _scannedDevices.asStateFlow()

    private val _connectedDevice = MutableStateFlow<DiscoveredDevice?>(null)
    val connectedDevice: StateFlow<DiscoveredDevice?> = _connectedDevice.asStateFlow()

    private val _connectionStatus = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _batteryState = MutableStateFlow(BatteryState())
    val batteryState: StateFlow<BatteryState> = _batteryState.asStateFlow()

    private val _gattServices = MutableStateFlow<List<GattServiceInfo>>(emptyList())
    val gattServices: StateFlow<List<GattServiceInfo>> = _gattServices.asStateFlow()

    private val _gattConnected = MutableStateFlow(false)
    val gattConnected: StateFlow<Boolean> = _gattConnected.asStateFlow()

    private val _gattLogs = MutableStateFlow<List<GattLogEntry>>(emptyList())
    val gattLogs: StateFlow<List<GattLogEntry>> = _gattLogs.asStateFlow()

    private val _classicSdpUuids = MutableStateFlow<List<String>>(emptyList())
    val classicSdpUuids: StateFlow<List<String>> = _classicSdpUuids.asStateFlow()

    private val _noiseSupport = MutableStateFlow(NoiseControlSupport.UNKNOWN)
    val noiseSupport: StateFlow<NoiseControlSupport> = _noiseSupport.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _autoPopupTrigger = MutableStateFlow<DiscoveredDevice?>(null)
    val autoPopupTrigger: StateFlow<DiscoveredDevice?> = _autoPopupTrigger.asStateFlow()

    private var a2dpProxy: BluetoothA2dp? = null
    private var headsetProxy: BluetoothHeadset? = null
    private var discoveryReceiverRegistered = false

    private val gattReader = GattBatteryReader(
        context = context,
        onBatteryUpdate = { gattBattery ->
            // BLE GATT Battery Service always takes priority over Classic BT fallback
            _batteryState.value = gattBattery
        },
        onServicesInspected = { services, support ->
            _gattServices.value = services
            _noiseSupport.value = support
        },
        onConnectionStateChanged = { connected ->
            _gattConnected.value = connected
        },
        onLogEntry = { entry ->
            _gattLogs.value = (listOf(entry) + _gattLogs.value).take(40)
        },
        onConnectionError = { msg ->
            _statusMessage.value = msg
            if (_noiseSupport.value == NoiseControlSupport.UNKNOWN) {
                _noiseSupport.value = NoiseControlSupport.UNSUPPORTED_GENERIC_HARDWARE
            }
        }
    )

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = proxy as? BluetoothA2dp
                BluetoothProfile.HEADSET -> headsetProxy = proxy as? BluetoothHeadset
            }
            checkCurrentlyConnectedAudioDevice()
        }

        override fun onServiceDisconnected(profile: Int) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = null
                BluetoothProfile.HEADSET -> headsetProxy = null
            }
        }
    }

    private val discoveryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    _isBluetoothEnabled.value = state == BluetoothAdapter.STATE_ON
                    if (state == BluetoothAdapter.STATE_ON) refreshPairedDevices()
                }
                BluetoothDevice.ACTION_FOUND -> {
                    val device = extractDevice(intent) ?: return
                    val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE)
                        .takeIf { it != Short.MIN_VALUE }?.toInt()
                    upsertScannedDevice(device, isBle = false, rssi = rssi)
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _isScanning.value = false
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val device = extractDevice(intent) ?: return
                    val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE)
                    if (bondState == BluetoothDevice.BOND_BONDED) {
                        _statusMessage.value = "Paired with ${safeName(device)}"
                        refreshPairedDevices()
                        connectToDevice(device)
                    }
                }
                BluetoothDevice.ACTION_UUID -> {
                    val device = extractDevice(intent) ?: return
                    if (_connectedDevice.value?.address == device.address) {
                        val uuids = device.uuids?.map { it.uuid.toString().lowercase() }.orEmpty()
                        if (uuids.isNotEmpty()) _classicSdpUuids.value = uuids
                    }
                }
            }
        }
    }

    private val bleScanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            upsertScannedDevice(device, isBle = true, rssi = result.rssi)
        }

        override fun onScanFailed(errorCode: Int) {
            _statusMessage.value = "BLE scan error ($errorCode). Classic scan still active."
        }
    }

    fun start() {
        _isBluetoothEnabled.value = adapter?.isEnabled == true
        registerDiscoveryReceiver()
        bindProfiles()
        refreshPairedDevices()
        checkCurrentlyConnectedAudioDevice()
    }

    fun stop() {
        stopScan()
        unregisterDiscoveryReceiver()
        try {
            a2dpProxy?.let { adapter?.closeProfileProxy(BluetoothProfile.A2DP, it) }
            headsetProxy?.let { adapter?.closeProfileProxy(BluetoothProfile.HEADSET, it) }
        } catch (_: Exception) {
        }
        gattReader.close()
    }

    fun refreshPairedDevices() {
        if (!PermissionHelper.hasBluetoothConnect(context)) return
        val btAdapter = adapter ?: return
        val bonded = runCatching { btAdapter.bondedDevices.orEmpty() }.getOrDefault(emptySet())
        _pairedDevices.value = bonded
            .map { toDiscoveredDevice(it, isBle = false, rssi = null) }
            .sortedWith(compareByDescending<DiscoveredDevice> { it.isAudioDevice }.thenBy { it.name })
    }

    fun checkCurrentlyConnectedAudioDevice() {
        if (!PermissionHelper.hasBluetoothConnect(context)) return
        val active = runCatching {
            a2dpProxy?.connectedDevices?.firstOrNull()
                ?: headsetProxy?.connectedDevices?.firstOrNull()
        }.getOrNull()

        if (active != null) {
            val model = toDiscoveredDevice(active, isBle = false, rssi = null)
            _connectedDevice.value = model
            _connectionStatus.value = ConnectionStatus.CONNECTED
            readMetadataBattery(active)
            readClassicSdpUuids(active)
            if (_gattServices.value.isEmpty()) {
                gattReader.connectAndInspect(active)
            }
        }
    }

    fun startScan() {
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled) {
            _statusMessage.value = "Turn on Bluetooth to scan for earbuds."
            return
        }
        if (!PermissionHelper.hasBluetoothScan(context)) {
            _statusMessage.value = "Bluetooth Scan permission is required."
            return
        }
        _scannedDevices.value = emptyList()
        _isScanning.value = true

        // 1. Classic Bluetooth Discovery (finds replica earbuds in pairing mode)
        runCatching {
            if (btAdapter.isDiscovering) btAdapter.cancelDiscovery()
            btAdapter.startDiscovery()
        }

        // 2. BLE Scan (finds GATT battery beacons / BLE advertisements)
        runCatching {
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            btAdapter.bluetoothLeScanner?.startScan(null, settings, bleScanCallback)
        }
    }

    fun stopScan() {
        _isScanning.value = false
        val btAdapter = adapter ?: return
        if (!PermissionHelper.hasBluetoothScan(context)) return
        runCatching {
            if (btAdapter.isDiscovering) btAdapter.cancelDiscovery()
            btAdapter.bluetoothLeScanner?.stopScan(bleScanCallback)
        }
    }

    fun pairOrConnect(target: DiscoveredDevice) {
        val device = target.bluetoothDevice ?: run {
            runCatching { adapter?.getRemoteDevice(target.address) }.getOrNull()
        } ?: return

        if (!PermissionHelper.hasBluetoothConnect(context)) {
            _statusMessage.value = "Bluetooth Connect permission is required."
            return
        }

        stopScan()
        if (device.bondState != BluetoothDevice.BOND_BONDED) {
            _connectionStatus.value = ConnectionStatus.CONNECTING
            _statusMessage.value = "Pairing with ${target.name}..."
            runCatching { device.createBond() }
                .onFailure { _statusMessage.value = "Pairing failed: ${it.message}" }
        } else {
            connectToDevice(device)
        }
    }

    fun connectToDevice(device: BluetoothDevice) {
        if (!PermissionHelper.hasBluetoothConnect(context)) return
        val model = toDiscoveredDevice(device, isBle = false, rssi = null)
        _connectionStatus.value = ConnectionStatus.CONNECTING
        _connectedDevice.value = model
        _statusMessage.value = "Connecting to ${model.name}..."

        // Standard reflection fallback to request A2DP/HFP connect on bonded devices
        val requestedA2dp = invokeProfileConnect(a2dpProxy, device)
        val requestedHfp = invokeProfileConnect(headsetProxy, device)

        // Always read metadata battery + inspect BLE GATT
        readMetadataBattery(device)
        gattReader.connectAndInspect(device)

        val alreadyConnected = runCatching {
            a2dpProxy?.connectedDevices?.any { it.address == device.address } == true ||
                headsetProxy?.connectedDevices?.any { it.address == device.address } == true
        }.getOrDefault(false)

        if (alreadyConnected) {
            _connectionStatus.value = ConnectionStatus.CONNECTED
            _autoPopupTrigger.value = model
            _statusMessage.value = "Connected to ${model.name}"
        } else if (!requestedA2dp && !requestedHfp) {
            _statusMessage.value = "Select ${model.name} in Android Bluetooth Settings if audio doesn't route automatically."
        }
    }

    fun refreshBatteryAndGatt() {
        val device = _connectedDevice.value?.bluetoothDevice ?: return
        readClassicSdpUuids(device)
        readMetadataBattery(device)
        gattReader.connectAndInspect(device)
    }

    fun readGattCharacteristic(serviceUuid: String, charUuid: String) {
        gattReader.readCharacteristic(serviceUuid, charUuid)
    }

    fun toggleGattNotify(serviceUuid: String, charUuid: String, enable: Boolean) {
        gattReader.toggleNotify(serviceUuid, charUuid, enable)
    }

    fun writeGattHex(serviceUuid: String, charUuid: String, hex: String, withoutResponse: Boolean): Boolean {
        return gattReader.writeHex(serviceUuid, charUuid, hex, withoutResponse)
    }

    fun clearGattLogs() {
        _gattLogs.value = emptyList()
    }

    private fun readClassicSdpUuids(device: BluetoothDevice) {
        if (!PermissionHelper.hasBluetoothConnect(context)) return
        runCatching {
            val cached = device.uuids?.map { it.uuid.toString().lowercase() }.orEmpty()
            if (cached.isNotEmpty()) {
                _classicSdpUuids.value = cached
            }
            device.fetchUuidsWithSdp()
        }
    }

    fun onExternalConnectionEvent(address: String?, name: String?, connected: Boolean) {
        if (connected) {
            val device = address?.let { runCatching { adapter?.getRemoteDevice(it) }.getOrNull() }
            val model = device?.let { toDiscoveredDevice(it, false, null) }
                ?: DiscoveredDevice(
                    name = name ?: "Bluetooth Earbuds",
                    address = address ?: "00:00:00:00:00:00",
                    isBonded = true,
                    isAudioDevice = true
                )
            _connectedDevice.value = model
            _connectionStatus.value = ConnectionStatus.CONNECTED
            _autoPopupTrigger.value = model
            if (device != null) {
                readMetadataBattery(device)
                gattReader.connectAndInspect(device)
            }
        } else {
            if (_connectedDevice.value?.address == address || address == null) {
                _connectionStatus.value = ConnectionStatus.DISCONNECTED
                _connectedDevice.value = null
                _batteryState.value = BatteryState()
                _gattServices.value = emptyList()
                _noiseSupport.value = NoiseControlSupport.UNKNOWN
                gattReader.close()
            }
        }
    }

    fun onExternalBatteryBroadcast(address: String?, level: Int) {
        if (level !in 0..100) return
        val currentAddr = _connectedDevice.value?.address
        if (currentAddr == null || currentAddr == address) {
            val existing = _batteryState.value
            // Preserve granular L/R/Case readings if already available
            _batteryState.value = existing.copy(
                combinedPercent = level,
                source = if (existing.leftPercent != null || existing.casePercent != null) {
                    existing.source
                } else {
                    BatterySource.BLUETOOTH_BROADCAST
                },
                updatedAtMillis = System.currentTimeMillis()
            )
        }
    }

    fun consumeAutoPopupTrigger() {
        _autoPopupTrigger.value = null
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private fun readMetadataBattery(device: BluetoothDevice) {
        if (!PermissionHelper.hasBluetoothConnect(context)) return

        var left: Int? = null
        var right: Int? = null
        var caseLevel: Int? = null
        var combined: Int? = null

        // 1. Safe reflection on Android's hidden BluetoothDevice.getBatteryLevel()
        runCatching {
            val method = device.javaClass.getMethod("getBatteryLevel")
            val value = method.invoke(device) as? Int
            if (value != null && value in 0..100) combined = value
        }

        // 2. Safe reflection on BluetoothDevice.getMetadata(int) for untethered earbuds (API 29+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val getMetadata = device.javaClass.getMethod("getMetadata", Int::class.javaPrimitiveType)
                left = parseMetadataPercent(getMetadata.invoke(device, METADATA_UNTETHERED_LEFT_BATTERY) as? ByteArray)
                right = parseMetadataPercent(getMetadata.invoke(device, METADATA_UNTETHERED_RIGHT_BATTERY) as? ByteArray)
                caseLevel = parseMetadataPercent(getMetadata.invoke(device, METADATA_UNTETHERED_CASE_BATTERY) as? ByteArray)
            }
        }

        if (left != null || right != null || caseLevel != null || combined != null) {
            _batteryState.value = BatteryState(
                leftPercent = left,
                rightPercent = right,
                casePercent = caseLevel,
                combinedPercent = combined,
                source = BatterySource.BLUETOOTH_METADATA,
                updatedAtMillis = System.currentTimeMillis()
            )
        }
    }

    private fun parseMetadataPercent(bytes: ByteArray?): Int? {
        if (bytes == null || bytes.isEmpty()) return null
        return bytes.toString(Charsets.UTF_8).trim().toIntOrNull()?.takeIf { it in 0..100 }
    }

    private fun invokeProfileConnect(proxy: BluetoothProfile?, device: BluetoothDevice): Boolean {
        if (proxy == null) return false
        return runCatching {
            val method = proxy.javaClass.getMethod("connect", BluetoothDevice::class.java)
            method.invoke(proxy, device) as? Boolean ?: false
        }.getOrDefault(false)
    }

    private fun upsertScannedDevice(device: BluetoothDevice, isBle: Boolean, rssi: Int?) {
        val model = toDiscoveredDevice(device, isBle = isBle, rssi = rssi)
        // Skip nameless noise beacons unless they're already bonded or audio devices
        if (model.name == "Unknown Device" && !model.isAudioDevice && !model.isBonded) return

        val list = _scannedDevices.value.toMutableList()
        val existingIdx = list.indexOfFirst { it.address == model.address }
        if (existingIdx >= 0) {
            val prev = list[existingIdx]
            list[existingIdx] = prev.copy(
                name = if (model.name != "Unknown Device") model.name else prev.name,
                rssi = rssi ?: prev.rssi,
                isBle = prev.isBle || model.isBle,
                isAudioDevice = prev.isAudioDevice || model.isAudioDevice
            )
        } else {
            list.add(model)
        }
        _scannedDevices.value = list.sortedWith(
            compareByDescending<DiscoveredDevice> { it.isAudioDevice }
                .thenByDescending { it.name.contains("buds", ignoreCase = true) }
                .thenByDescending { it.rssi ?: -120 }
        )
    }

    private fun toDiscoveredDevice(
        device: BluetoothDevice,
        isBle: Boolean,
        rssi: Int?
    ): DiscoveredDevice {
        val major = runCatching { device.bluetoothClass?.majorDeviceClass }.getOrNull()
        val isAudio = major == BluetoothClass.Device.Major.AUDIO_VIDEO
        return DiscoveredDevice(
            name = safeName(device),
            address = device.address,
            isBonded = runCatching { device.bondState == BluetoothDevice.BOND_BONDED }.getOrDefault(false),
            isBle = isBle,
            isAudioDevice = isAudio,
            rssi = rssi,
            bluetoothDevice = device
        )
    }

    private fun safeName(device: BluetoothDevice): String {
        return runCatching { device.name?.takeIf { it.isNotBlank() } }.getOrNull() ?: "Unknown Device"
    }

    private fun bindProfiles() {
        val btAdapter = adapter ?: return
        runCatching {
            btAdapter.getProfileProxy(context, profileListener, BluetoothProfile.A2DP)
            btAdapter.getProfileProxy(context, profileListener, BluetoothProfile.HEADSET)
        }
    }

    private fun registerDiscoveryReceiver() {
        if (discoveryReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_UUID)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(discoveryReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(discoveryReceiver, filter)
        }
        discoveryReceiverRegistered = true
    }

    private fun unregisterDiscoveryReceiver() {
        if (!discoveryReceiverRegistered) return
        runCatching { context.unregisterReceiver(discoveryReceiver) }
        discoveryReceiverRegistered = false
    }

    private fun extractDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }

    companion object {
        // Android BluetoothDevice metadata keys (AOSP)
        private const val METADATA_UNTETHERED_LEFT_BATTERY = 10
        private const val METADATA_UNTETHERED_RIGHT_BATTERY = 11
        private const val METADATA_UNTETHERED_CASE_BATTERY = 12
    }
}

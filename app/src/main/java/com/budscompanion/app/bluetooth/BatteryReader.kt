package com.budscompanion.app.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import com.budscompanion.app.data.BatterySource
import com.budscompanion.app.data.BatteryState
import com.budscompanion.app.data.BleAdvLogEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Multi-method Battery & Charging reader tailored for replica/generic Galaxy Buds2 Pro:
 *
 * 1. Primary: BLE GATT Battery Service (0x180F / 0x2A19) with 0x2904 descriptor mapping (via GattBatteryReader).
 * 2. Fallback: Classic Bluetooth HFP reflection (`getBatteryLevel()`, `getMetadata()` for L/R/Case + charging flags)
 *    and `android.bluetooth.device.action.BATTERY_LEVEL_CHANGED` broadcast.
 * 3. Discovery: Passive BLE Advertisement scanner filtering by connected device MAC or name and logging raw
 *    `scanRecord.manufacturerSpecificData` bytes so case lid-open broadcasts can be inspected.
 */
@SuppressLint("MissingPermission")
class BatteryReader(
    private val context: Context
) {
    private val bluetoothManager = context.getSystemService(BluetoothManager::class.java)
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val _isAdvScanning = MutableStateFlow(false)
    val isAdvScanning: StateFlow<Boolean> = _isAdvScanning.asStateFlow()

    private val _advLogs = MutableStateFlow<List<BleAdvLogEntry>>(emptyList())
    val advLogs: StateFlow<List<BleAdvLogEntry>> = _advLogs.asStateFlow()

    private var targetMac: String? = null
    private var targetName: String? = null

    private val passiveScanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val record = result.scanRecord ?: return
            val mac = device.address.orEmpty()
            val name = runCatching { record.deviceName ?: device.name }.getOrNull().orEmpty()

            val matchesTarget = matchesConnectedTarget(mac, name)
            if (!matchesTarget) return

            val msd = record.manufacturerSpecificData ?: return
            if (msd.size() == 0) return

            for (i in 0 until msd.size()) {
                val manufacturerId = msd.keyAt(i)
                val bytes = msd.valueAt(i) ?: continue
                if (bytes.isEmpty()) continue
                val hex = bytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

                val entry = BleAdvLogEntry(
                    timestampMillis = System.currentTimeMillis(),
                    deviceName = name.ifBlank { targetName ?: "Unknown BLE" },
                    address = mac,
                    rssi = result.rssi,
                    manufacturerId = manufacturerId,
                    hexBytes = hex
                )
                val current = _advLogs.value
                // Deduplicate consecutive identical frames from the same address+id
                val isDuplicate = current.firstOrNull()?.let {
                    it.address == entry.address &&
                        it.manufacturerId == entry.manufacturerId &&
                        it.hexBytes == entry.hexBytes &&
                        (entry.timestampMillis - it.timestampMillis) < 2_500L
                } == true
                if (!isDuplicate) {
                    _advLogs.value = (listOf(entry) + current).take(30)
                }
            }
        }
    }

    /**
     * Method 2: Reads Classic Bluetooth HFP combined level + untethered L/R/Case battery
     * and real charging metadata (`METADATA_MAIN_CHARGING`, `METADATA_UNTETHERED_*_CHARGING`)
     * via safe reflection on Android's BluetoothDevice.
     */
    fun readClassicMetadataBattery(device: BluetoothDevice): BatteryState? {
        if (!PermissionHelper.hasBluetoothConnect(context)) return null

        var left: Int? = null
        var right: Int? = null
        var caseLevel: Int? = null
        var combined: Int? = null
        var leftCharging = false
        var rightCharging = false
        var caseCharging = false
        var mainCharging = false
        var sawChargingKey = false
        var chargingSource = "None (not broadcast)"

        // HFP standard reflection: BluetoothDevice.getBatteryLevel()
        runCatching {
            val method = device.javaClass.getMethod("getBatteryLevel")
            val value = method.invoke(device) as? Int
            if (value != null && value in 0..100) combined = value
        }

        // Android BluetoothDevice metadata (API 29+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val getMetadata = device.javaClass.getMethod("getMetadata", Int::class.javaPrimitiveType)
                left = parseMetadataPercent(getMetadata.invoke(device, METADATA_UNTETHERED_LEFT_BATTERY) as? ByteArray)
                right = parseMetadataPercent(getMetadata.invoke(device, METADATA_UNTETHERED_RIGHT_BATTERY) as? ByteArray)
                caseLevel = parseMetadataPercent(getMetadata.invoke(device, METADATA_UNTETHERED_CASE_BATTERY) as? ByteArray)
                    ?.takeIf { it > 0 }
                if (combined == null) {
                    combined = parseMetadataPercent(getMetadata.invoke(device, METADATA_MAIN_BATTERY) as? ByteArray)
                }

                val leftChgBytes = getMetadata.invoke(device, METADATA_UNTETHERED_LEFT_CHARGING) as? ByteArray
                val rightChgBytes = getMetadata.invoke(device, METADATA_UNTETHERED_RIGHT_CHARGING) as? ByteArray
                val caseChgBytes = getMetadata.invoke(device, METADATA_UNTETHERED_CASE_CHARGING) as? ByteArray
                val mainChgBytes = getMetadata.invoke(device, METADATA_MAIN_CHARGING) as? ByteArray

                leftCharging = parseMetadataBoolean(leftChgBytes)
                rightCharging = parseMetadataBoolean(rightChgBytes)
                caseCharging = parseMetadataBoolean(caseChgBytes)
                mainCharging = parseMetadataBoolean(mainChgBytes)

                val sawUntethered = leftChgBytes != null || rightChgBytes != null || caseChgBytes != null
                val sawMain = mainChgBytes != null
                if (sawUntethered) {
                    sawChargingKey = true
                    chargingSource = "Android Metadata (UNTETHERED_CHARGING)"
                } else if (sawMain) {
                    sawChargingKey = true
                    chargingSource = "Android Metadata (MAIN_CHARGING)"
                }
            }
        }

        if (left == null && right == null && caseLevel == null && combined == null && !sawChargingKey) return null

        return BatteryState(
            leftPercent = left,
            rightPercent = right,
            casePercent = caseLevel,
            combinedPercent = combined,
            leftCharging = leftCharging,
            rightCharging = rightCharging,
            caseCharging = caseCharging,
            mainCharging = mainCharging,
            chargingSource = chargingSource,
            source = BatterySource.BLUETOOTH_METADATA,
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    /**
     * Method 2b: Merge system `BATTERY_LEVEL_CHANGED` broadcast without wiping granular L/R/Case readings.
     */
    fun mergeBroadcastLevel(existing: BatteryState, level: Int): BatteryState {
        if (level !in 0..100) return existing
        return existing.copy(
            combinedPercent = level,
            source = if (existing.hasSeparateBuds || existing.hasSeparateCase) {
                existing.source
            } else {
                BatterySource.BLUETOOTH_BROADCAST
            },
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    /**
     * Method 3: Start passive BLE Advertisement scanning filtered by connected device MAC or name.
     */
    fun startPassiveAdvScan(deviceMac: String?, deviceName: String?) {
        if (!PermissionHelper.hasBluetoothScan(context)) return
        val scanner = adapter?.takeIf { it.isEnabled }?.bluetoothLeScanner ?: return

        targetMac = deviceMac?.uppercase()
        targetName = deviceName?.trim()
        stopPassiveAdvScan()

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_POWER)
            .build()

        runCatching {
            scanner.startScan(null, settings, passiveScanCallback)
            _isAdvScanning.value = true
        }.onFailure {
            _isAdvScanning.value = false
        }
    }

    fun stopPassiveAdvScan() {
        if (!_isAdvScanning.value) return
        if (!PermissionHelper.hasBluetoothScan(context)) {
            _isAdvScanning.value = false
            return
        }
        runCatching {
            adapter?.bluetoothLeScanner?.stopScan(passiveScanCallback)
        }
        _isAdvScanning.value = false
    }

    fun clearAdvLogs() {
        _advLogs.value = emptyList()
    }

    fun release() {
        stopPassiveAdvScan()
    }

    private fun matchesConnectedTarget(mac: String, advName: String): Boolean {
        val wantedMac = targetMac
        val wantedName = targetName
        // When no target is set yet, match common Buds advertisements so lid-open packets are visible
        if (wantedMac.isNullOrBlank() && wantedName.isNullOrBlank()) {
            return advName.contains("buds", ignoreCase = true) ||
                advName.contains("galaxy", ignoreCase = true)
        }
        if (!wantedMac.isNullOrBlank() && mac.equals(wantedMac, ignoreCase = true)) return true
        if (!wantedName.isNullOrBlank() && advName.isNotBlank()) {
            if (advName.contains(wantedName, ignoreCase = true) ||
                wantedName.contains(advName, ignoreCase = true)
            ) return true
        }
        return advName.contains("buds", ignoreCase = true)
    }

    private fun parseMetadataPercent(bytes: ByteArray?): Int? {
        if (bytes == null || bytes.isEmpty()) return null
        return bytes.toString(Charsets.UTF_8).trim().toIntOrNull()?.takeIf { it in 0..100 }
    }

    private fun parseMetadataBoolean(bytes: ByteArray?): Boolean {
        if (bytes == null || bytes.isEmpty()) return false
        return bytes.toString(Charsets.UTF_8).trim().equals("true", ignoreCase = true)
    }

    companion object {
        // Exact AOSP BluetoothDevice metadata keys
        private const val METADATA_UNTETHERED_LEFT_BATTERY = 10
        private const val METADATA_UNTETHERED_RIGHT_BATTERY = 11
        private const val METADATA_UNTETHERED_CASE_BATTERY = 12
        private const val METADATA_UNTETHERED_LEFT_CHARGING = 13
        private const val METADATA_UNTETHERED_RIGHT_CHARGING = 14
        private const val METADATA_UNTETHERED_CASE_CHARGING = 15
        private const val METADATA_MAIN_BATTERY = 18
        private const val METADATA_MAIN_CHARGING = 19
    }
}

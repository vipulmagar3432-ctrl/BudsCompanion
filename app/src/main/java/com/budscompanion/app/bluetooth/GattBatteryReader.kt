package com.budscompanion.app.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import com.budscompanion.app.data.BatterySource
import com.budscompanion.app.data.BatteryState
import com.budscompanion.app.data.GattCharacteristicInfo
import com.budscompanion.app.data.GattServiceInfo
import com.budscompanion.app.data.NoiseControlSupport
import java.util.UUID

/**
 * Connects over BLE GATT to inspect services, probe for generic ANC control characteristics,
 * and read standard Bluetooth Battery Service (0x180F / 0x2A19) values.
 *
 * Also supports reading multiple Battery Service instances when replica earbuds expose
 * separate Left / Right / Case characteristics.
 */
@SuppressLint("MissingPermission")
class GattBatteryReader(
    private val context: Context,
    private val onBatteryUpdate: (BatteryState) -> Unit,
    private val onServicesInspected: (List<GattServiceInfo>, NoiseControlSupport) -> Unit,
    private val onConnectionError: (String) -> Unit
) {
    private var gatt: BluetoothGatt? = null
    private val pendingReads = ArrayDeque<BluetoothGattCharacteristic>()
    private var pendingNotifyReadChar: BluetoothGattCharacteristic? = null
    private val batteryReadings = mutableListOf<Pair<String, Int>>()
    private val cachedValuePreviews = mutableMapOf<String, String>()
    private var inspectedServices: List<GattServiceInfo> = emptyList()
    private var detectedNoiseSupport: NoiseControlSupport = NoiseControlSupport.UNKNOWN

    fun connectAndInspect(device: BluetoothDevice) {
        if (!PermissionHelper.hasBluetoothConnect(context)) {
            onConnectionError("BLUETOOTH_CONNECT permission is required for GATT inspection.")
            return
        }
        close()
        batteryReadings.clear()
        cachedValuePreviews.clear()
        pendingReads.clear()

        gatt = device.connectGatt(
            context,
            false,
            gattCallback,
            BluetoothDevice.TRANSPORT_LE
        )
    }

    fun refreshBattery() {
        val activeGatt = gatt ?: return
        if (!PermissionHelper.hasBluetoothConnect(context)) return
        batteryReadings.clear()
        pendingReads.clear()

        activeGatt.services
            .filter { it.uuid == BATTERY_SERVICE_UUID }
            .forEach { service ->
                service.characteristics
                    .filter { it.uuid == BATTERY_LEVEL_CHAR_UUID }
                    .forEach { char -> pendingReads.addLast(char) }
            }
        readNextCharacteristic(activeGatt)
    }

    fun close() {
        try {
            if (PermissionHelper.hasBluetoothConnect(context)) {
                gatt?.disconnect()
                gatt?.close()
            }
        } catch (_: SecurityException) {
            // Ignored if permissions were revoked mid-session
        } finally {
            gatt = null
            pendingReads.clear()
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                gatt.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    onConnectionError("BLE GATT unavailable (code $status). Falling back to Classic BT metadata.")
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                onConnectionError("Service discovery failed (code $status).")
                return
            }

            var hasKnownAncCharacteristic = false
            pendingReads.clear()

            val mappedServices = gatt.services.map { service ->
                val chars = service.characteristics.map { ch ->
                    val uuidStr = ch.uuid.toString().lowercase()
                    if (KNOWN_ANC_CHARACTERISTIC_UUIDS.contains(uuidStr)) {
                        hasKnownAncCharacteristic = true
                    }
                    if (service.uuid == BATTERY_SERVICE_UUID && ch.uuid == BATTERY_LEVEL_CHAR_UUID) {
                        pendingReads.addLast(ch)
                    } else if (ch.uuid == DEVICE_NAME_CHAR_UUID || ch.uuid == MANUFACTURER_NAME_CHAR_UUID) {
                        pendingReads.addLast(ch)
                    }
                    GattCharacteristicInfo(
                        uuid = uuidStr,
                        propertiesLabel = formatProperties(ch.properties),
                        cachedValuePreview = cachedValuePreviews[uuidStr]
                    )
                }
                GattServiceInfo(
                    serviceUuid = service.uuid.toString().lowercase(),
                    label = labelForService(service.uuid),
                    characteristics = chars
                )
            }

            inspectedServices = mappedServices
            detectedNoiseSupport = if (hasKnownAncCharacteristic) {
                NoiseControlSupport.SUPPORTED_GATT
            } else {
                NoiseControlSupport.UNSUPPORTED_GENERIC_HARDWARE
            }

            onServicesInspected(inspectedServices, detectedNoiseSupport)
            readNextCharacteristic(gatt)
        }

        @Deprecated("Used on API < 33")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                handleCharacteristicBytes(
                    gatt,
                    characteristic,
                    if (status == BluetoothGatt.GATT_SUCCESS) characteristic.value else null
                )
            }
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            handleCharacteristicBytes(
                gatt,
                characteristic,
                if (status == BluetoothGatt.GATT_SUCCESS) value else null
            )
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            val charToRead = pendingNotifyReadChar
            pendingNotifyReadChar = null
            if (charToRead != null) {
                runCatching { gatt.readCharacteristic(charToRead) }
                    .onFailure { readNextCharacteristic(gatt) }
            } else {
                readNextCharacteristic(gatt)
            }
        }
    }

    private fun handleCharacteristicBytes(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray?
    ) {
        val uuidStr = characteristic.uuid.toString().lowercase()
        if (value != null && value.isNotEmpty()) {
            when (characteristic.uuid) {
                BATTERY_LEVEL_CHAR_UUID -> {
                    val level = (value[0].toInt() and 0xFF).coerceIn(0, 100)
                    val descriptorHint = characteristic.getDescriptor(PRESENTATION_FORMAT_UUID)
                        ?.uuid?.toString().orEmpty()
                    val key = "${characteristic.instanceId}:$descriptorHint"
                    batteryReadings.add(key to level)
                    cachedValuePreviews[uuidStr] = "$level%"
                    publishBatteryReadings()
                }
                DEVICE_NAME_CHAR_UUID, MANUFACTURER_NAME_CHAR_UUID -> {
                    val text = value.toString(Charsets.UTF_8).trim()
                    if (text.isNotEmpty()) {
                        cachedValuePreviews[uuidStr] = text
                    }
                }
            }

            // Refresh inspector preview
            inspectedServices = inspectedServices.map { service ->
                service.copy(
                    characteristics = service.characteristics.map { ch ->
                        val preview = cachedValuePreviews[ch.uuid]
                        if (preview != null) ch.copy(cachedValuePreview = preview) else ch
                    }
                )
            }
            onServicesInspected(inspectedServices, detectedNoiseSupport)
        }
        readNextCharacteristic(gatt)
    }

    private fun readNextCharacteristic(gatt: BluetoothGatt) {
        val next = pendingReads.removeFirstOrNull() ?: return
        try {
            // Enable notify if battery characteristic supports it; wait for onDescriptorWrite before reading
            if (next.uuid == BATTERY_LEVEL_CHAR_UUID &&
                (next.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
            ) {
                val cccd = next.getDescriptor(CCCD_UUID)
                if (cccd != null) {
                    gatt.setCharacteristicNotification(next, true)
                    pendingNotifyReadChar = next
                    val writeStarted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        gatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) ==
                            android.bluetooth.BluetoothStatusCodes.SUCCESS
                    } else {
                        @Suppress("DEPRECATION")
                        cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        @Suppress("DEPRECATION")
                        gatt.writeDescriptor(cccd)
                    }
                    if (writeStarted) return
                    pendingNotifyReadChar = null
                }
            }
            gatt.readCharacteristic(next)
        } catch (_: SecurityException) {
            onConnectionError("Permission revoked while reading GATT characteristic.")
        }
    }

    private fun publishBatteryReadings() {
        val values = batteryReadings.map { it.second }
        if (values.isEmpty()) return

        val state = when {
            values.size >= 3 -> BatteryState(
                leftPercent = values[0],
                rightPercent = values[1],
                casePercent = values[2],
                combinedPercent = (values[0] + values[1]) / 2,
                source = BatterySource.GATT_BATTERY_SERVICE,
                updatedAtMillis = System.currentTimeMillis()
            )
            values.size == 2 -> BatteryState(
                leftPercent = values[0],
                rightPercent = values[1],
                combinedPercent = (values[0] + values[1]) / 2,
                source = BatterySource.GATT_BATTERY_SERVICE,
                updatedAtMillis = System.currentTimeMillis()
            )
            else -> BatteryState(
                combinedPercent = values[0],
                source = BatterySource.GATT_BATTERY_SERVICE,
                updatedAtMillis = System.currentTimeMillis()
            )
        }
        onBatteryUpdate(state)
    }

    private fun formatProperties(props: Int): String {
        val labels = mutableListOf<String>()
        if ((props and BluetoothGattCharacteristic.PROPERTY_READ) != 0) labels += "READ"
        if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) labels += "WRITE"
        if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) labels += "WRITE_NR"
        if ((props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) labels += "NOTIFY"
        if ((props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) labels += "INDICATE"
        return if (labels.isEmpty()) "NONE" else labels.joinToString(" • ")
    }

    private fun labelForService(uuid: UUID): String = when (uuid) {
        BATTERY_SERVICE_UUID -> "Battery Service (0x180F)"
        GENERIC_ACCESS_UUID -> "Generic Access (0x1800)"
        GENERIC_ATTRIBUTE_UUID -> "Generic Attribute (0x1801)"
        DEVICE_INFO_UUID -> "Device Information (0x180A)"
        else -> {
            val shortHex = uuid.toString().substring(4, 8).uppercase()
            if (uuid.toString().endsWith("-0000-1000-8000-00805f9b34fb", ignoreCase = true)) {
                "Bluetooth Service (0x$shortHex)"
            } else {
                "Vendor Service"
            }
        }
    }

    companion object {
        val BATTERY_SERVICE_UUID: UUID = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
        val BATTERY_LEVEL_CHAR_UUID: UUID = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")
        val GENERIC_ACCESS_UUID: UUID = UUID.fromString("00001800-0000-1000-8000-00805f9b34fb")
        val GENERIC_ATTRIBUTE_UUID: UUID = UUID.fromString("00001801-0000-1000-8000-00805f9b34fb")
        val DEVICE_INFO_UUID: UUID = UUID.fromString("0000180a-0000-1000-8000-00805f9b34fb")
        val DEVICE_NAME_CHAR_UUID: UUID = UUID.fromString("00002a00-0000-1000-8000-00805f9b34fb")
        val MANUFACTURER_NAME_CHAR_UUID: UUID = UUID.fromString("00002a29-0000-1000-8000-00805f9b34fb")
        val PRESENTATION_FORMAT_UUID: UUID = UUID.fromString("00002904-0000-1000-8000-00805f9b34fb")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        // Reserved for verified open ANC control characteristics (most generic replicas do NOT expose these)
        val KNOWN_ANC_CHARACTERISTIC_UUIDS: Set<String> = emptySet()
    }
}

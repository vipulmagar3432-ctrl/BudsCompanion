package com.budscompanion.app.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.os.Build
import com.budscompanion.app.data.BatterySource
import com.budscompanion.app.data.BatteryState
import com.budscompanion.app.data.GattCharacteristicInfo
import com.budscompanion.app.data.GattLogEntry
import com.budscompanion.app.data.GattServiceInfo
import com.budscompanion.app.data.NoiseControlSupport
import java.util.UUID

/**
 * Connects over BLE GATT to:
 * 1. Read standard Bluetooth Battery Service (0x180F / 0x2A19) first — supporting multiple
 *    instances (Left / Right / Case) and live GATT notifications.
 * 2. Discover all services & characteristics for GattInspectorSheet.
 * 3. Execute live manual "Test Write" hex commands, reads, and notify subscriptions
 *    with a full TX/RX/NOTIFY logger for discovering vendor ANC commands.
 */
@SuppressLint("MissingPermission")
class GattBatteryReader(
    private val context: Context,
    private val onBatteryUpdate: (BatteryState) -> Unit,
    private val onServicesInspected: (List<GattServiceInfo>, NoiseControlSupport) -> Unit,
    private val onConnectionStateChanged: (Boolean) -> Unit,
    private val onLogEntry: (GattLogEntry) -> Unit,
    private val onConnectionError: (String) -> Unit
) {
    private var gatt: BluetoothGatt? = null
    private val pendingReads = ArrayDeque<BluetoothGattCharacteristic>()
    private val pendingDescriptorReads = ArrayDeque<BluetoothGattDescriptor>()
    private val presentationFormatDescriptions = mutableMapOf<Int, Int>() // char instanceId -> 0x2904 description uint16
    private var pendingNotifyReadChar: BluetoothGattCharacteristic? = null
    private val batteryReadings = mutableListOf<Pair<String, Int>>()
    private val chargingByInstance = mutableMapOf<Int, Boolean>()
    private var gattChargingSource: String = "None (not broadcast)"
    private val cachedValuePreviews = mutableMapOf<String, String>()
    private val notifyEnabledKeys = mutableSetOf<String>()
    private val characteristicMap = mutableMapOf<String, BluetoothGattCharacteristic>()
    private var inspectedServices: List<GattServiceInfo> = emptyList()
    private var detectedNoiseSupport: NoiseControlSupport = NoiseControlSupport.UNKNOWN

    fun connectAndInspect(device: BluetoothDevice) {
        if (!PermissionHelper.hasBluetoothConnect(context)) {
            onConnectionError("BLUETOOTH_CONNECT permission is required for GATT inspection.")
            return
        }
        close()
        batteryReadings.clear()
        chargingByInstance.clear()
        gattChargingSource = "None (not broadcast)"
        cachedValuePreviews.clear()
        notifyEnabledKeys.clear()
        characteristicMap.clear()
        pendingReads.clear()
        pendingDescriptorReads.clear()
        presentationFormatDescriptions.clear()

        log("INFO", "GATT", "", "Connecting to ${device.address} (TRANSPORT_LE)...")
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

    fun readCharacteristic(serviceUuid: String, charUuid: String): Boolean {
        val activeGatt = gatt ?: run {
            log("ERR", shortUuid(charUuid), "", "Not connected over BLE GATT")
            return false
        }
        val ch = characteristicMap[charKey(serviceUuid, charUuid)] ?: run {
            log("ERR", shortUuid(charUuid), "", "Characteristic not found")
            return false
        }
        return try {
            val ok = activeGatt.readCharacteristic(ch)
            log(if (ok) "INFO" else "ERR", shortUuid(charUuid), "", if (ok) "Read requested" else "Read rejected")
            ok
        } catch (e: SecurityException) {
            log("ERR", shortUuid(charUuid), "", "Permission denied: ${e.message}")
            false
        }
    }

    fun toggleNotify(serviceUuid: String, charUuid: String, enable: Boolean): Boolean {
        val activeGatt = gatt ?: run {
            log("ERR", shortUuid(charUuid), "", "Not connected over BLE GATT")
            return false
        }
        val key = charKey(serviceUuid, charUuid)
        val ch = characteristicMap[key] ?: run {
            log("ERR", shortUuid(charUuid), "", "Characteristic not found")
            return false
        }

        return try {
            activeGatt.setCharacteristicNotification(ch, enable)
            val cccd = ch.getDescriptor(CCCD_UUID)
            if (cccd != null) {
                val payload = if (enable) {
                    if ((ch.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) {
                        BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    } else {
                        BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                    }
                } else {
                    BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE
                }

                val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    activeGatt.writeDescriptor(cccd, payload) == BluetoothStatusCodes.SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    cccd.value = payload
                    @Suppress("DEPRECATION")
                    activeGatt.writeDescriptor(cccd)
                }
                if (ok) {
                    if (enable) notifyEnabledKeys.add(key) else notifyEnabledKeys.remove(key)
                    publishServices()
                }
                log(
                    if (ok) "INFO" else "ERR",
                    shortUuid(charUuid),
                    payload.toHexString(),
                    if (enable) "Enable notify/indicate" else "Disable notify/indicate"
                )
                ok
            } else {
                if (enable) notifyEnabledKeys.add(key) else notifyEnabledKeys.remove(key)
                publishServices()
                log("INFO", shortUuid(charUuid), "", "Local notify toggled (no CCCD 0x2902)")
                true
            }
        } catch (e: SecurityException) {
            log("ERR", shortUuid(charUuid), "", "Permission denied: ${e.message}")
            false
        }
    }

    fun writeHex(
        serviceUuid: String,
        charUuid: String,
        hexString: String,
        withoutResponse: Boolean = false
    ): Boolean {
        val activeGatt = gatt ?: run {
            log("ERR", shortUuid(charUuid), "", "Not connected over BLE GATT")
            return false
        }
        val bytes = parseHexString(hexString) ?: run {
            log("ERR", shortUuid(charUuid), hexString.trim(), "Invalid hex payload (use e.g. 01 02 FF)")
            return false
        }
        val ch = characteristicMap[charKey(serviceUuid, charUuid)] ?: run {
            log("ERR", shortUuid(charUuid), bytes.toHexString(), "Characteristic not found")
            return false
        }

        val writeType = if (withoutResponse) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }

        return try {
            val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                activeGatt.writeCharacteristic(ch, bytes, writeType) == BluetoothStatusCodes.SUCCESS
            } else {
                @Suppress("DEPRECATION")
                ch.writeType = writeType
                @Suppress("DEPRECATION")
                ch.value = bytes
                @Suppress("DEPRECATION")
                activeGatt.writeCharacteristic(ch)
            }
            log(
                if (started) "TX" else "ERR",
                shortUuid(charUuid),
                bytes.toHexString(),
                when {
                    !started -> "Write rejected by Android GATT stack"
                    withoutResponse -> "Write No-Response sent"
                    else -> "Write sent (awaiting ACK)"
                }
            )
            started
        } catch (e: SecurityException) {
            log("ERR", shortUuid(charUuid), bytes.toHexString(), "Permission denied: ${e.message}")
            false
        }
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
            pendingNotifyReadChar = null
            onConnectionStateChanged(false)
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                onConnectionStateChanged(true)
                log("INFO", "GATT", "", "Connected — discovering services...")
                gatt.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                onConnectionStateChanged(false)
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    val hint = if (status == 147) "timeout (Classic BT only)" else "code $status"
                    log("ERR", "GATT", "", "Disconnected: $hint")
                    onConnectionError("BLE GATT unavailable ($hint). Using Classic BT HFP fallback.")
                } else {
                    log("INFO", "GATT", "", "Disconnected cleanly")
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                log("ERR", "GATT", "", "Service discovery failed (code $status)")
                onConnectionError("Service discovery failed (code $status).")
                return
            }

            var hasKnownAncCharacteristic = false
            pendingReads.clear()
            characteristicMap.clear()

            val mappedServices = gatt.services.map { service ->
                val svcUuidStr = service.uuid.toString().lowercase()
                val chars = service.characteristics.map { ch ->
                    val uuidStr = ch.uuid.toString().lowercase()
                    val key = charKey(svcUuidStr, uuidStr)
                    characteristicMap[key] = ch

                    if (KNOWN_ANC_CHARACTERISTIC_UUIDS.contains(uuidStr)) {
                        hasKnownAncCharacteristic = true
                    }
                    if (service.uuid == BATTERY_SERVICE_UUID && (
                            ch.uuid == BATTERY_LEVEL_CHAR_UUID ||
                                ch.uuid == BATTERY_POWER_STATE_CHAR_UUID ||
                                ch.uuid == BATTERY_LEVEL_STATE_CHAR_UUID
                            )
                    ) {
                        pendingReads.addLast(ch)
                        ch.getDescriptor(PRESENTATION_FORMAT_UUID)?.let { fmtDesc ->
                            pendingDescriptorReads.addLast(fmtDesc)
                        }
                    } else if (ch.uuid == DEVICE_NAME_CHAR_UUID || ch.uuid == MANUFACTURER_NAME_CHAR_UUID) {
                        pendingReads.addLast(ch)
                    }

                    val props = ch.properties
                    GattCharacteristicInfo(
                        uuid = uuidStr,
                        serviceUuid = svcUuidStr,
                        propertiesLabel = formatProperties(props),
                        cachedValuePreview = cachedValuePreviews[key],
                        isReadable = (props and BluetoothGattCharacteristic.PROPERTY_READ) != 0,
                        isWritable = (props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0,
                        isWriteNoResponse = (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0,
                        isNotifiable = (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ||
                            (props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0,
                        notificationsEnabled = notifyEnabledKeys.contains(key)
                    )
                }
                GattServiceInfo(
                    serviceUuid = svcUuidStr,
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

            log("INFO", "GATT", "", "Discovered ${mappedServices.size} services")
            publishServices()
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
                    if (status == BluetoothGatt.GATT_SUCCESS) characteristic.value else null,
                    direction = "RX",
                    advanceQueue = true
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
                if (status == BluetoothGatt.GATT_SUCCESS) value else null,
                direction = "RX",
                advanceQueue = true
            )
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            val short = shortUuid(characteristic.uuid.toString())
            if (status == BluetoothGatt.GATT_SUCCESS) {
                log("INFO", short, "", "Write ACK OK")
            } else {
                log("ERR", short, "", "Write failed (status $status)")
            }
        }

        @Deprecated("Used on API < 33")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                handleCharacteristicBytes(
                    gatt,
                    characteristic,
                    characteristic.value,
                    direction = "NOTIFY",
                    advanceQueue = false
                )
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleCharacteristicBytes(
                gatt,
                characteristic,
                value,
                direction = "NOTIFY",
                advanceQueue = false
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

        @Deprecated("Used on API < 33")
        override fun onDescriptorRead(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                handleDescriptorBytes(
                    gatt,
                    descriptor,
                    if (status == BluetoothGatt.GATT_SUCCESS) descriptor.value else null
                )
            }
        }

        override fun onDescriptorRead(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int,
            value: ByteArray
        ) {
            handleDescriptorBytes(
                gatt,
                descriptor,
                if (status == BluetoothGatt.GATT_SUCCESS) value else null
            )
        }
    }

    private fun handleDescriptorBytes(
        gatt: BluetoothGatt,
        descriptor: BluetoothGattDescriptor,
        value: ByteArray?
    ) {
        if (descriptor.uuid == PRESENTATION_FORMAT_UUID && value != null && value.size >= 7) {
            // Bluetooth SIG Characteristic Presentation Format (0x2904): description uint16 LE at bytes 5..6
            val desc = (value[5].toInt() and 0xFF) or ((value[6].toInt() and 0xFF) shl 8)
            val instId = descriptor.characteristic?.instanceId ?: -1
            if (instId >= 0) {
                presentationFormatDescriptions[instId] = desc
            }
            log("RX", "0x2904", value.toHexString(), "Format desc=0x%04X (inst=$instId)".format(desc))
            publishBatteryReadings()
        }
        readNextCharacteristic(gatt)
    }

    private fun handleCharacteristicBytes(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray?,
        direction: String,
        advanceQueue: Boolean
    ) {
        val svcUuidStr = characteristic.service?.uuid?.toString()?.lowercase().orEmpty()
        val uuidStr = characteristic.uuid.toString().lowercase()
        val key = charKey(svcUuidStr, uuidStr)

        if (value != null && value.isNotEmpty()) {
            val hex = value.toHexString()
            val preview = when (characteristic.uuid) {
                BATTERY_LEVEL_CHAR_UUID -> {
                    val level = (value[0].toInt() and 0xFF).coerceIn(0, 100)
                    val descriptorHint = characteristic.getDescriptor(PRESENTATION_FORMAT_UUID)
                        ?.uuid?.toString().orEmpty()
                    val readingKey = "${characteristic.instanceId}:$descriptorHint"
                    // Update existing reading for this instance if notified again
                    val existingIdx = batteryReadings.indexOfFirst { it.first == readingKey }
                    if (existingIdx >= 0) {
                        batteryReadings[existingIdx] = readingKey to level
                    } else {
                        batteryReadings.add(readingKey to level)
                    }
                    publishBatteryReadings()
                    "$level%"
                }
                BATTERY_POWER_STATE_CHAR_UUID -> {
                    // Bluetooth SIG 0x2A1A Battery Power State:
                    // Bits 4..5: 0b00=Unknown, 0b01=Not Chargeable, 0b10=Not Charging, 0b11=Charging
                    val flags = value[0].toInt() and 0xFF
                    val chargingBits = (flags shr 4) and 0x03
                    val isCharging = chargingBits == 0x03
                    chargingByInstance[characteristic.instanceId] = isCharging
                    gattChargingSource = "BLE GATT 0x2A1A (Battery Power State)"
                    publishBatteryReadings()
                    if (isCharging) "Charging ($hex)" else "Not charging ($hex)"
                }
                BATTERY_LEVEL_STATE_CHAR_UUID -> {
                    // Bluetooth SIG 0x2A1B Battery Level State:
                    // Optional level byte + power state byte (bits 4..5 == 0b11 means Charging)
                    val powerByte = if (value.size >= 2) value[1].toInt() and 0xFF else value[0].toInt() and 0xFF
                    val chargingBits = (powerByte shr 4) and 0x03
                    val isCharging = chargingBits == 0x03
                    chargingByInstance[characteristic.instanceId] = isCharging
                    gattChargingSource = "BLE GATT 0x2A1B (Battery Level State)"
                    if (value.size >= 2) {
                        val level = (value[0].toInt() and 0xFF).coerceIn(0, 100)
                        val readingKey = "${characteristic.instanceId}:2a1b"
                        val existingIdx = batteryReadings.indexOfFirst { it.first == readingKey }
                        if (existingIdx >= 0) batteryReadings[existingIdx] = readingKey to level
                        else batteryReadings.add(readingKey to level)
                    }
                    publishBatteryReadings()
                    if (isCharging) "Charging ($hex)" else "Not charging ($hex)"
                }
                DEVICE_NAME_CHAR_UUID, MANUFACTURER_NAME_CHAR_UUID -> {
                    value.toString(Charsets.UTF_8).trim().ifEmpty { hex }
                }
                else -> hex
            }
            cachedValuePreviews[key] = preview
            log(direction, shortUuid(uuidStr), hex, if (preview != hex) preview else "")
            publishServices()
        }
        if (advanceQueue) {
            readNextCharacteristic(gatt)
        }
    }

    private fun publishServices() {
        inspectedServices = inspectedServices.map { service ->
            service.copy(
                characteristics = service.characteristics.map { ch ->
                    val key = charKey(service.serviceUuid, ch.uuid)
                    ch.copy(
                        cachedValuePreview = cachedValuePreviews[key] ?: ch.cachedValuePreview,
                        notificationsEnabled = notifyEnabledKeys.contains(key)
                    )
                }
            )
        }
        onServicesInspected(inspectedServices, detectedNoiseSupport)
    }

    private fun readNextCharacteristic(gatt: BluetoothGatt) {
        val next = pendingReads.removeFirstOrNull() ?: run {
            val nextDesc = pendingDescriptorReads.removeFirstOrNull() ?: return
            runCatching { gatt.readDescriptor(nextDesc) }
            return
        }
        try {
            val isBatteryStateChar = next.uuid == BATTERY_LEVEL_CHAR_UUID ||
                next.uuid == BATTERY_POWER_STATE_CHAR_UUID ||
                next.uuid == BATTERY_LEVEL_STATE_CHAR_UUID
            if (isBatteryStateChar &&
                (next.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
            ) {
                val cccd = next.getDescriptor(CCCD_UUID)
                if (cccd != null) {
                    val svcUuidStr = next.service?.uuid?.toString()?.lowercase().orEmpty()
                    val key = charKey(svcUuidStr, next.uuid.toString().lowercase())
                    gatt.setCharacteristicNotification(next, true)
                    notifyEnabledKeys.add(key)
                    pendingNotifyReadChar = next
                    val writeStarted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        gatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) ==
                            BluetoothStatusCodes.SUCCESS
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
        if (batteryReadings.isEmpty() && chargingByInstance.isEmpty()) return

        var left: Int? = null
        var right: Int? = null
        var caseLevel: Int? = null
        var leftCharging = false
        var rightCharging = false
        var caseCharging = false
        var mainCharging = false
        val fallbackList = mutableListOf<Int>()

        // Use 0x2904 Presentation Format description codes when present (Bluetooth SIG Namespace)
        for ((readingKey, level) in batteryReadings) {
            val instId = readingKey.substringBefore(":").toIntOrNull() ?: -1
            val desc = presentationFormatDescriptions[instId]
            val instCharging = chargingByInstance[instId] == true
            when (desc) {
                DESC_LEFT, DESC_PRIMARY_LEFT -> {
                    left = level
                    if (instCharging) leftCharging = true
                }
                DESC_RIGHT, DESC_PRIMARY_RIGHT -> {
                    right = level
                    if (instCharging) rightCharging = true
                }
                DESC_CASE, DESC_MAIN_CASE -> {
                    caseLevel = level.takeIf { it > 0 }
                    if (instCharging) caseCharging = true
                }
                else -> {
                    fallbackList.add(level)
                    if (instCharging) mainCharging = true
                }
            }
        }

        // If 0x2A1A/0x2A1B exposed a charging flag on a different instanceId than 0x2A19, apply safely
        if (!leftCharging && !rightCharging && !caseCharging && !mainCharging && chargingByInstance.values.any { it }) {
            mainCharging = true
        }

        val state = if (left != null || right != null || caseLevel != null) {
            val avg = listOfNotNull(left, right).takeIf { it.isNotEmpty() }?.average()?.toInt()
            BatteryState(
                leftPercent = left ?: fallbackList.getOrNull(0),
                rightPercent = right ?: fallbackList.getOrNull(1),
                casePercent = caseLevel ?: fallbackList.getOrNull(2)?.takeIf { it > 0 },
                combinedPercent = avg ?: fallbackList.firstOrNull(),
                leftCharging = leftCharging,
                rightCharging = rightCharging,
                caseCharging = caseCharging,
                mainCharging = mainCharging,
                chargingSource = gattChargingSource,
                source = BatterySource.GATT_BATTERY_SERVICE,
                updatedAtMillis = System.currentTimeMillis()
            )
        } else {
            val values = batteryReadings.map { it.second }
            when {
                values.size >= 3 -> BatteryState(
                    leftPercent = values[0],
                    rightPercent = values[1],
                    casePercent = values[2].takeIf { it > 0 },
                    combinedPercent = (values[0] + values[1]) / 2,
                    mainCharging = mainCharging,
                    chargingSource = gattChargingSource,
                    source = BatterySource.GATT_BATTERY_SERVICE,
                    updatedAtMillis = System.currentTimeMillis()
                )
                values.size == 2 -> BatteryState(
                    leftPercent = values[0],
                    rightPercent = values[1],
                    combinedPercent = (values[0] + values[1]) / 2,
                    mainCharging = mainCharging,
                    chargingSource = gattChargingSource,
                    source = BatterySource.GATT_BATTERY_SERVICE,
                    updatedAtMillis = System.currentTimeMillis()
                )
                else -> BatteryState(
                    combinedPercent = values.firstOrNull(),
                    mainCharging = mainCharging,
                    chargingSource = gattChargingSource,
                    source = BatterySource.GATT_BATTERY_SERVICE,
                    updatedAtMillis = System.currentTimeMillis()
                )
            }
        }
        onBatteryUpdate(state)
    }

    private fun log(direction: String, uuidShort: String, hexPayload: String, note: String) {
        onLogEntry(
            GattLogEntry(
                timestampMillis = System.currentTimeMillis(),
                direction = direction,
                uuidShort = uuidShort,
                hexPayload = hexPayload,
                note = note
            )
        )
    }

    private fun charKey(serviceUuid: String, charUuid: String): String =
        "${serviceUuid.lowercase()}|${charUuid.lowercase()}"

    private fun shortUuid(uuid: String): String =
        if (uuid.length >= 8) "0x${uuid.substring(4, 8).uppercase()}" else uuid.uppercase()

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
        val BATTERY_POWER_STATE_CHAR_UUID: UUID = UUID.fromString("00002a1a-0000-1000-8000-00805f9b34fb")
        val BATTERY_LEVEL_STATE_CHAR_UUID: UUID = UUID.fromString("00002a1b-0000-1000-8000-00805f9b34fb")
        val GENERIC_ACCESS_UUID: UUID = UUID.fromString("00001800-0000-1000-8000-00805f9b34fb")
        val GENERIC_ATTRIBUTE_UUID: UUID = UUID.fromString("00001801-0000-1000-8000-00805f9b34fb")
        val DEVICE_INFO_UUID: UUID = UUID.fromString("0000180a-0000-1000-8000-00805f9b34fb")
        val DEVICE_NAME_CHAR_UUID: UUID = UUID.fromString("00002a00-0000-1000-8000-00805f9b34fb")
        val MANUFACTURER_NAME_CHAR_UUID: UUID = UUID.fromString("00002a29-0000-1000-8000-00805f9b34fb")
        val PRESENTATION_FORMAT_UUID: UUID = UUID.fromString("00002904-0000-1000-8000-00805f9b34fb")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        // Reserved for verified open ANC control characteristics (most generic replicas do NOT expose these)
        val KNOWN_ANC_CHARACTERISTIC_UUIDS: Set<String> = emptySet()

        // Bluetooth SIG 0x2904 descriptor description values used by multi-battery TWS earbuds
        private const val DESC_LEFT = 0x010D
        private const val DESC_RIGHT = 0x010E
        private const val DESC_CASE = 0x0101
        private const val DESC_PRIMARY_LEFT = 0x0001
        private const val DESC_PRIMARY_RIGHT = 0x0002
        private const val DESC_MAIN_CASE = 0x0003

        fun parseHexString(input: String): ByteArray? {
            val cleaned = input
                .replace("0x", "", ignoreCase = true)
                .replace(",", "")
                .replace(":", "")
                .replace("-", "")
                .replace("\\s+".toRegex(), "")
                .trim()
            if (cleaned.isEmpty() || cleaned.length % 2 != 0) return null
            return runCatching {
                ByteArray(cleaned.length / 2) { i ->
                    cleaned.substring(i * 2, i * 2 + 2).toInt(16).toByte()
                }
            }.getOrNull()
        }

        private fun ByteArray.toHexString(): String =
            joinToString(" ") { byte -> "%02X".format(byte.toInt() and 0xFF) }
    }
}

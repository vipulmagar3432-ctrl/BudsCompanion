package com.budscompanion.app.data

import android.bluetooth.BluetoothDevice

enum class BudColorTheme(val displayName: String) {
    GRAPHITE("Graphite"),
    BORA_PURPLE("Bora Purple"),
    WHITE("White")
}

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}

enum class BatterySource(val label: String) {
    NONE("Not reported"),
    GATT_BATTERY_SERVICE("BLE GATT 0x180F"),
    BLUETOOTH_METADATA("Classic BT HFP / Metadata"),
    BLUETOOTH_BROADCAST("Battery Broadcast"),
    BLE_ADVERTISEMENT("BLE Advertisement"),
    MANUAL_CASE("Manual Case Log"),
    SAMPLE_PREVIEW("Unavailable")
}

data class BatteryState(
    val leftPercent: Int? = null,
    val rightPercent: Int? = null,
    val casePercent: Int? = null,
    val combinedPercent: Int? = null,
    val leftCharging: Boolean = false,
    val rightCharging: Boolean = false,
    val caseCharging: Boolean = false,
    val mainCharging: Boolean = false,
    val chargingSource: String = "None (not broadcast)",
    val isManualCaseOverride: Boolean = false,
    val source: BatterySource = BatterySource.NONE,
    val updatedAtMillis: Long = 0L
) {
    // Clean aliases for requested BatteryReader state model
    val leftLevel: Int? get() = leftPercent
    val rightLevel: Int? get() = rightPercent
    val caseLevel: Int? get() = validCasePercent
    val isLeftCharging: Boolean get() = leftCharging
    val isRightCharging: Boolean get() = rightCharging
    val isCaseCharging: Boolean get() = caseCharging

    val hasAnyReading: Boolean
        get() = leftPercent != null || rightPercent != null || validCasePercent != null || combinedPercent != null

    /** Treat null or bogus 0% placeholder from generic firmware as "not broadcast". */
    val validCasePercent: Int?
        get() = casePercent?.takeIf { it > 0 }

    val hasSeparateBuds: Boolean
        get() = leftPercent != null || rightPercent != null

    val hasSeparateCase: Boolean
        get() = validCasePercent != null

    val isSingleCombinedOnly: Boolean
        get() = !hasSeparateBuds && !hasSeparateCase && combinedPercent != null

    val effectiveLeft: Int?
        get() = leftPercent ?: combinedPercent

    val effectiveRight: Int?
        get() = rightPercent ?: combinedPercent

    val anyCharging: Boolean
        get() = leftCharging || rightCharging || caseCharging || mainCharging

    val hasChargingStateSignal: Boolean
        get() = chargingSource != "None (not broadcast)" && chargingSource.isNotBlank()
}

data class BleAdvLogEntry(
    val timestampMillis: Long,
    val deviceName: String,
    val address: String,
    val rssi: Int,
    val manufacturerId: Int,
    val hexBytes: String
) {
    val manufacturerIdHex: String
        get() = "0x%04X".format(manufacturerId)
}

data class DiscoveredDevice(
    val name: String,
    val address: String,
    val isBonded: Boolean = false,
    val isBle: Boolean = false,
    val isAudioDevice: Boolean = false,
    val rssi: Int? = null,
    val bluetoothDevice: BluetoothDevice? = null
)

data class GattServiceInfo(
    val serviceUuid: String,
    val label: String,
    val characteristics: List<GattCharacteristicInfo>
)

data class GattCharacteristicInfo(
    val uuid: String,
    val serviceUuid: String = "",
    val propertiesLabel: String,
    val cachedValuePreview: String? = null,
    val isReadable: Boolean = false,
    val isWritable: Boolean = false,
    val isWriteNoResponse: Boolean = false,
    val isNotifiable: Boolean = false,
    val notificationsEnabled: Boolean = false
) {
    val shortUuid: String
        get() = if (uuid.length >= 8) "0x${uuid.substring(4, 8).uppercase()}" else uuid.uppercase()
}

data class GattLogEntry(
    val timestampMillis: Long,
    val direction: String, // TX, RX, NOTIFY, INFO, ERR
    val uuidShort: String,
    val hexPayload: String,
    val note: String = ""
)

enum class NoiseControlMode(val label: String, val shortLabel: String) {
    ANC("Active Noise Canceling", "ANC"),
    OFF("Off", "Off"),
    AMBIENT("Ambient Sound", "Ambient")
}

enum class NoiseControlSupport {
    UNKNOWN,
    UNSUPPORTED_GENERIC_HARDWARE,
    SUPPORTED_GATT
}

enum class EqPreset(val label: String, val bandPercents: List<Float>) {
    NORMAL("Normal", listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f)),
    BASS_BOOST("Bass Boost", listOf(0.86f, 0.72f, 0.50f, 0.46f, 0.50f)),
    SOFT("Soft", listOf(0.45f, 0.52f, 0.60f, 0.42f, 0.34f)),
    DYNAMIC("Dynamic", listOf(0.78f, 0.54f, 0.44f, 0.66f, 0.80f)),
    CLEAR("Clear", listOf(0.42f, 0.48f, 0.62f, 0.78f, 0.74f)),
    TREBLE_BOOST("Treble Boost", listOf(0.48f, 0.48f, 0.54f, 0.76f, 0.90f)),
    CUSTOM("Custom", listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f))
}

data class EqBand(
    val index: Int,
    val label: String,
    val centerFreqHz: Int,
    val normalizedLevel: Float // 0f..1f (0.5f == 0 dB)
)

data class EqualizerState(
    val isAvailable: Boolean = false,
    val isEnabled: Boolean = true,
    val preset: EqPreset = EqPreset.NORMAL,
    val bands: List<EqBand> = defaultEqBands(),
    val bassBoostStrength: Int = 250, // 0..1000
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val statusNote: String = "Attaches to global Android audio output"
)

fun defaultEqBands(): List<EqBand> = listOf(
    EqBand(0, "60 Hz", 60, 0.5f),
    EqBand(1, "230 Hz", 230, 0.5f),
    EqBand(2, "910 Hz", 910, 0.5f),
    EqBand(3, "3.6 kHz", 3600, 0.5f),
    EqBand(4, "14 kHz", 14000, 0.5f)
)

enum class TouchGesture(val label: String, val hint: String) {
    SINGLE_PRESS("Single Press", "1 tap on earbud"),
    DOUBLE_PRESS("Double Press", "2 quick taps"),
    TRIPLE_PRESS("Triple Press", "3 quick taps"),
    LONG_PRESS("Long Press", "Hold for 650ms+")
}

enum class TouchAction(val label: String) {
    PLAY_PAUSE("Play / Pause"),
    NEXT_TRACK("Next Track"),
    PREVIOUS_TRACK("Previous Track"),
    VOLUME_UP("Volume Up"),
    VOLUME_DOWN("Volume Down"),
    VOICE_ASSISTANT("Voice Assistant"),
    DISABLED("Disabled")
}

data class TouchMappingConfig(
    val enabled: Boolean = true,
    val singlePress: TouchAction = TouchAction.PLAY_PAUSE,
    val doublePress: TouchAction = TouchAction.NEXT_TRACK,
    val triplePress: TouchAction = TouchAction.PREVIOUS_TRACK,
    val longPress: TouchAction = TouchAction.VOICE_ASSISTANT
) {
    fun actionFor(gesture: TouchGesture): TouchAction = when (gesture) {
        TouchGesture.SINGLE_PRESS -> singlePress
        TouchGesture.DOUBLE_PRESS -> doublePress
        TouchGesture.TRIPLE_PRESS -> triplePress
        TouchGesture.LONG_PRESS -> longPress
    }

    fun withMapping(gesture: TouchGesture, action: TouchAction): TouchMappingConfig = when (gesture) {
        TouchGesture.SINGLE_PRESS -> copy(singlePress = action)
        TouchGesture.DOUBLE_PRESS -> copy(doublePress = action)
        TouchGesture.TRIPLE_PRESS -> copy(triplePress = action)
        TouchGesture.LONG_PRESS -> copy(longPress = action)
    }

    val activeCount: Int
        get() = listOf(singlePress, doublePress, triplePress, longPress)
            .count { it != TouchAction.DISABLED }
}

data class LastKnownLocation(
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val accuracyMeters: Float,
    val timestampMillis: Long,
    val deviceName: String
)

data class TouchEventLog(
    val gesture: TouchGesture,
    val action: TouchAction,
    val timestampMillis: Long,
    val source: String,
    val rawKeyCode: Int? = null,
    val rawKeyName: String? = null
)

data class PermissionStatus(
    val bluetoothScan: Boolean = false,
    val bluetoothConnect: Boolean = false,
    val location: Boolean = false,
    val notifications: Boolean = false,
    val recordAudio: Boolean = false
) {
    val bluetoothReady: Boolean
        get() = bluetoothScan && bluetoothConnect

    val allCoreGranted: Boolean
        get() = bluetoothReady && location
}

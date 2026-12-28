package com.budscompanion.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.budscompanion.app.data.BatteryState
import com.budscompanion.app.data.BudsPreferences
import com.budscompanion.app.data.TouchEventLog
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class BluetoothBroadcastEvent(
    val action: String,
    val deviceName: String?,
    val deviceAddress: String?,
    val batteryLevel: Int? = null
)

class BudsApplication : Application() {

    lateinit var preferences: BudsPreferences
        private set

    private val _btEvents = MutableSharedFlow<BluetoothBroadcastEvent>(extraBufferCapacity = 16)
    val btEvents: SharedFlow<BluetoothBroadcastEvent> = _btEvents.asSharedFlow()

    private val _touchEvents = MutableSharedFlow<TouchEventLog>(extraBufferCapacity = 16)
    val touchEvents: SharedFlow<TouchEventLog> = _touchEvents.asSharedFlow()

    private val _touchServiceRunning = MutableStateFlow(false)
    val touchServiceRunning: StateFlow<Boolean> = _touchServiceRunning.asStateFlow()

    // Shared live battery & device state consumed identically by DashboardScreen & PopupOverlayService
    private val _liveBattery = MutableStateFlow(BatteryState())
    val liveBattery: StateFlow<BatteryState> = _liveBattery.asStateFlow()

    private val _liveDeviceName = MutableStateFlow("Galaxy Buds2 Pro")
    val liveDeviceName: StateFlow<String> = _liveDeviceName.asStateFlow()

    private val _liveConnected = MutableStateFlow(false)
    val liveConnected: StateFlow<Boolean> = _liveConnected.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        preferences = BudsPreferences(this)
        createNotificationChannels()
    }

    fun emitBluetoothEvent(event: BluetoothBroadcastEvent) {
        _btEvents.tryEmit(event)
    }

    fun emitTouchEvent(event: TouchEventLog) {
        _touchEvents.tryEmit(event)
    }

    fun setTouchServiceRunning(running: Boolean) {
        _touchServiceRunning.value = running
    }

    fun updateLiveBattery(state: BatteryState) {
        _liveBattery.value = state
    }

    fun updateLiveDevice(name: String, connected: Boolean) {
        _liveDeviceName.value = name
        _liveConnected.value = connected
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return

            val connectionChannel = NotificationChannel(
                CHANNEL_CONNECTION,
                getString(R.string.notification_channel_connection),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Shows quick connection alerts and battery status when earbuds connect"
            }

            val touchChannel = NotificationChannel(
                CHANNEL_TOUCH_MAPPER,
                getString(R.string.notification_channel_touch),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps custom earbud touch control mapping active"
                setShowBadge(false)
            }

            val findChannel = NotificationChannel(
                CHANNEL_FIND_BUDS,
                getString(R.string.notification_channel_find),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Active alerts while ringing lost earbuds"
            }

            manager.createNotificationChannels(
                listOf(connectionChannel, touchChannel, findChannel)
            )
        }
    }

    companion object {
        const val CHANNEL_CONNECTION = "buds_connection_channel"
        const val CHANNEL_TOUCH_MAPPER = "buds_touch_mapper_channel"
        const val CHANNEL_FIND_BUDS = "buds_find_channel"

        const val EXTRA_SHOW_POPUP = "extra_show_popup"
        const val EXTRA_DEVICE_NAME = "extra_device_name"
        const val EXTRA_DEVICE_ADDRESS = "extra_device_address"
        const val EXTRA_BATTERY_LEVEL = "extra_battery_level"
    }
}

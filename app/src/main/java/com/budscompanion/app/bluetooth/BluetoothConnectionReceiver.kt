package com.budscompanion.app.bluetooth

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.budscompanion.app.BluetoothBroadcastEvent
import com.budscompanion.app.BudsApplication
import com.budscompanion.app.MainActivity
import com.budscompanion.app.R
import com.budscompanion.app.location.LocationTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Listens for system-level Classic Bluetooth connect/disconnect & battery broadcasts so:
 * 1. An Auto Pop-up notification opens the earbud battery card whenever the buds connect.
 * 2. The last known GPS location & address is automatically saved when earbuds disconnect.
 */
class BluetoothConnectionReceiver : BroadcastReceiver() {

    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = context.applicationContext as? BudsApplication ?: return
        val device = extractDevice(intent)
        val deviceName = if (PermissionHelper.hasBluetoothConnect(context)) {
            runCatching { device?.name }.getOrNull()
        } else {
            null
        }
        val deviceAddress = device?.address

        when (action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                app.emitBluetoothEvent(BluetoothBroadcastEvent(action, deviceName, deviceAddress))
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val autoPopup = app.preferences.autoPopupEnabled.first()
                        if (autoPopup) {
                            showConnectionNotification(
                                context = context,
                                deviceName = deviceName ?: "Bluetooth Earbuds",
                                deviceAddress = deviceAddress.orEmpty()
                            )
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                app.emitBluetoothEvent(BluetoothBroadcastEvent(action, deviceName, deviceAddress))
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val tracker = LocationTracker(context)
                        val location = tracker.captureCurrentLocation(deviceName ?: "Bluetooth Earbuds")
                        if (location != null) {
                            app.preferences.saveLastLocation(location)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
            BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED -> {
                val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
                if (state == BluetoothProfile.STATE_CONNECTED) {
                    app.emitBluetoothEvent(
                        BluetoothBroadcastEvent(BluetoothDevice.ACTION_ACL_CONNECTED, deviceName, deviceAddress)
                    )
                } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
                    app.emitBluetoothEvent(
                        BluetoothBroadcastEvent(BluetoothDevice.ACTION_ACL_DISCONNECTED, deviceName, deviceAddress)
                    )
                }
            }

            ACTION_BATTERY_LEVEL_CHANGED -> {
                val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                if (level in 0..100) {
                    app.emitBluetoothEvent(
                        BluetoothBroadcastEvent(action, deviceName, deviceAddress, batteryLevel = level)
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun showConnectionNotification(
        context: Context,
        deviceName: String,
        deviceAddress: String
    ) {
        if (!PermissionHelper.status(context).notifications) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(BudsApplication.EXTRA_SHOW_POPUP, true)
            putExtra(BudsApplication.EXTRA_DEVICE_NAME, deviceName)
            putExtra(BudsApplication.EXTRA_DEVICE_ADDRESS, deviceAddress)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_CONNECTED,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, BudsApplication.CHANNEL_CONNECTION)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("$deviceName connected")
            .setContentText("Tap to view battery levels, EQ, and noise controls")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_CONNECTED, notification)
        }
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
        const val ACTION_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
        private const val NOTIFICATION_ID_CONNECTED = 1001
    }
}

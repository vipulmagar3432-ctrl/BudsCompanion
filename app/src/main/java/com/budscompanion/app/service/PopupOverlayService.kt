package com.budscompanion.app.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.budscompanion.app.BudsApplication
import com.budscompanion.app.MainActivity
import com.budscompanion.app.R
import com.budscompanion.app.bluetooth.PermissionHelper
import com.budscompanion.app.data.BatteryState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Displays and live-updates the Buds connection pop-up notification using the exact same
 * shared live BatteryState as DashboardScreen and ConnectionPopupDialog.
 *
 * Smart fallback: never shows broken "Case 0%" labels — when only a single combined level
 * is reported, shows a clean single reading with a subtle "Case battery not broadcast" note.
 */
class PopupOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        val app = application as? BudsApplication ?: return

        scope.launch {
            combine(app.liveDeviceName, app.liveBattery, app.liveConnected) { name, battery, connected ->
                Triple(name, battery, connected)
            }.collect { (name, battery, connected) ->
                if (connected) {
                    postBatteryNotification(name, battery)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as? BudsApplication
        if (intent?.action == ACTION_DISMISS) {
            runCatching { NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID) }
            stopSelf()
            return START_NOT_STICKY
        }

        val name = intent?.getStringExtra(BudsApplication.EXTRA_DEVICE_NAME)
            ?: app?.liveDeviceName?.value
            ?: "Galaxy Buds2 Pro"
        val battery = app?.liveBattery?.value ?: BatteryState()
        postBatteryNotification(name, battery)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("MissingPermission")
    private fun postBatteryNotification(deviceName: String, battery: BatteryState) {
        if (!PermissionHelper.status(this).notifications) return

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(BudsApplication.EXTRA_SHOW_POPUP, true)
            putExtra(BudsApplication.EXTRA_DEVICE_NAME, deviceName)
        }
        val pendingOpen = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentLine = formatBatterySummary(battery)

        val notification = NotificationCompat.Builder(this, BudsApplication.CHANNEL_CONNECTION)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("$deviceName connected")
            .setContentText(contentLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentLine))
            .setColor(if (battery.anyCharging) 0xFF34C759.toInt() else 0xFF3E91FF.toInt())
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(pendingOpen)
            .build()

        runCatching {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun formatBatterySummary(battery: BatteryState): String {
        if (!battery.hasAnyReading) {
            return "Tap to view controls, EQ, and live battery status"
        }
        if (battery.isSingleCombinedOnly) {
            val bolt = if (battery.anyCharging) "⚡ " else ""
            return if (battery.hasChargingStateSignal) {
                "Battery: $bolt${battery.combinedPercent}% • ${battery.chargingSource}"
            } else {
                "Battery: ${battery.combinedPercent}% • Case battery not broadcast by hardware"
            }
        }
        return buildList {
            battery.effectiveLeft?.let { pct ->
                add("L ${if (battery.leftCharging) "⚡" else ""}$pct%")
            }
            battery.effectiveRight?.let { pct ->
                add("R ${if (battery.rightCharging) "⚡" else ""}$pct%")
            }
            battery.validCasePercent?.let { pct ->
                add("Case ${if (battery.caseCharging) "⚡" else ""}$pct%")
            }
        }.joinToString(" • ").ifBlank { "Tap to view battery levels & controls" }
    }

    companion object {
        const val ACTION_SHOW = "com.budscompanion.app.action.SHOW_POPUP_OVERLAY"
        const val ACTION_DISMISS = "com.budscompanion.app.action.DISMISS_POPUP_OVERLAY"
        private const val NOTIFICATION_ID = 1001

        fun show(context: Context, deviceName: String) {
            val intent = Intent(context, PopupOverlayService::class.java).apply {
                action = ACTION_SHOW
                putExtra(BudsApplication.EXTRA_DEVICE_NAME, deviceName)
            }
            runCatching { context.startService(intent) }
        }
    }
}

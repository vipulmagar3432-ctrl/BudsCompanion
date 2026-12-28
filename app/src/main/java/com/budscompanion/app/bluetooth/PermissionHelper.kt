package com.budscompanion.app.bluetooth

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.budscompanion.app.data.PermissionStatus

object PermissionHelper {

    fun requiredPermissions(): Array<String> {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms += Manifest.permission.BLUETOOTH_SCAN
            perms += Manifest.permission.BLUETOOTH_CONNECT
        }
        perms += Manifest.permission.ACCESS_FINE_LOCATION
        perms += Manifest.permission.ACCESS_COARSE_LOCATION
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms += Manifest.permission.POST_NOTIFICATIONS
        }
        return perms.toTypedArray()
    }

    fun status(context: Context): PermissionStatus {
        val scanGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            has(context, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            has(context, Manifest.permission.ACCESS_FINE_LOCATION) ||
                has(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        }

        val connectGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            has(context, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            true
        }

        val locationGranted = has(context, Manifest.permission.ACCESS_FINE_LOCATION) ||
            has(context, Manifest.permission.ACCESS_COARSE_LOCATION)

        val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            has(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }

        val recordAudioGranted = has(context, Manifest.permission.RECORD_AUDIO)

        return PermissionStatus(
            bluetoothScan = scanGranted,
            bluetoothConnect = connectGranted,
            location = locationGranted,
            notifications = notificationsGranted,
            recordAudio = recordAudioGranted
        )
    }

    fun hasBluetoothConnect(context: Context): Boolean = status(context).bluetoothConnect
    fun hasBluetoothScan(context: Context): Boolean = status(context).bluetoothScan
    fun hasLocation(context: Context): Boolean = status(context).location
    fun hasRecordAudio(context: Context): Boolean = status(context).recordAudio

    private fun has(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
    }
}

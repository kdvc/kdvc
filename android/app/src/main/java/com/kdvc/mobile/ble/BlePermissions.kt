package com.kdvc.mobile.ble

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat

/** Runtime permissions needed for BLE, which differ per Android version. */
object BlePermissions {

    /** What a student needs to hear the beacon. */
    fun forScanning(): Array<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> arrayOf(Manifest.permission.BLUETOOTH_SCAN)
        // Android 8–11 treat BLE scanning as a location access.
        else -> arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    /** What a teacher needs to broadcast (and to show the session notification). */
    fun forAdvertising(): Array<String> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
            add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()

    fun missing(context: Context, permissions: Array<String>): List<String> =
        permissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }

    /** Before Android 12, scan results are only delivered with location services on. */
    fun needsLocationServices(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return false
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return !LocationManagerCompat.isLocationEnabled(manager)
    }

    /** Notification permission isn't essential: the session works without it. */
    fun isEssential(permission: String): Boolean =
        permission != Manifest.permission.POST_NOTIFICATIONS
}

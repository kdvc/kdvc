package com.kdvc.mobile.ui.components

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.kdvc.mobile.ble.BlePermissions

enum class BluetoothPurpose { SCAN, ADVERTISE }

/**
 * Asks, in order and only when needed: runtime permissions, turning Bluetooth on,
 * and (Android 8–11 scanning) turning location services on. The action always
 * runs at the end: attendance still works with the 6-digit code without Bluetooth.
 */
@Composable
fun rememberBluetoothGate(purpose: BluetoothPurpose): (onReady: () -> Unit) -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun finish() {
        pending?.invoke()
        pending = null
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { finish() }

    fun askLocation() {
        if (purpose == BluetoothPurpose.SCAN && BlePermissions.needsLocationServices(context)) {
            runCatching { locationLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
                .onFailure { finish() }
        } else {
            finish()
        }
    }

    val enableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { askLocation() }

    fun askEnable() {
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        if (adapter != null && !adapter.isEnabled) {
            // Throws SecurityException on Android 12+ if BLUETOOTH_CONNECT was denied.
            runCatching { enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
                .onFailure { askLocation() }
        } else {
            askLocation()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { askEnable() }

    return { action ->
        pending = action
        val permissions = when (purpose) {
            BluetoothPurpose.SCAN -> BlePermissions.forScanning()
            BluetoothPurpose.ADVERTISE -> BlePermissions.forAdvertising()
        }
        val missing = BlePermissions.missing(context, permissions)
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        } else {
            askEnable()
        }
    }
}

package com.kdvc.mobile.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.ParcelUuid
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

data class BeaconSighting(
    val frame: BeaconFrame,
    val rssi: Int,
    val seenAt: Long,
)

class ScanFailedException(val errorCode: Int) : Exception("BLE scan failed: $errorCode")

@Singleton
class BleScanner @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val serviceUuid = ParcelUuid(BleProtocol.SERVICE_UUID)

    /**
     * Emits KDVC beacons only. The service-data filter lets the Bluetooth chip do
     * the matching (less battery) and keeps the scan alive with the screen off.
     * The flow fails with [ScanFailedException] if Android rejects the scan.
     */
    @SuppressLint("MissingPermission")
    fun scan(lowLatency: Boolean): Flow<BeaconSighting> = callbackFlow {
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null || !adapter.isEnabled) {
            close(ScanFailedException(ERROR_BLUETOOTH_OFF))
            return@callbackFlow
        }
        val filter = ScanFilter.Builder()
            .setServiceData(serviceUuid, byteArrayOf(BleProtocol.VERSION), byteArrayOf(0xFF.toByte()))
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(
                if (lowLatency) ScanSettings.SCAN_MODE_LOW_LATENCY else ScanSettings.SCAN_MODE_BALANCED,
            )
            .build()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val frame = BleProtocol.decode(result.scanRecord?.getServiceData(serviceUuid)) ?: return
                trySend(BeaconSighting(frame, result.rssi, System.currentTimeMillis()))
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { onScanResult(ScanSettings.CALLBACK_TYPE_ALL_MATCHES, it) }
            }

            override fun onScanFailed(errorCode: Int) {
                close(ScanFailedException(errorCode))
            }
        }
        try {
            scanner.startScan(listOf(filter), settings, callback)
        } catch (_: SecurityException) {
            close(ScanFailedException(ERROR_NO_PERMISSION))
            return@callbackFlow
        } catch (_: Exception) {
            close(ScanFailedException(ERROR_UNKNOWN))
            return@callbackFlow
        }
        awaitClose {
            try {
                scanner.stopScan(callback)
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        const val ERROR_BLUETOOTH_OFF = -1
        const val ERROR_NO_PERMISSION = -2
        const val ERROR_UNKNOWN = -3
    }
}

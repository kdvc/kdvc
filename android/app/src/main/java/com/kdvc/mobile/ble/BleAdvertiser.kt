package com.kdvc.mobile.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertisingSet
import android.bluetooth.le.AdvertisingSetCallback
import android.bluetooth.le.AdvertisingSetParameters
import android.content.Context
import android.os.ParcelUuid
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

sealed interface AdvertiseState {
    data object Idle : AdvertiseState
    data object Starting : AdvertiseState
    data object Advertising : AdvertiseState

    /** The phone can't act as a BLE peripheral (common on low-end devices). */
    data object Unsupported : AdvertiseState
    data class Failed(val reason: Int) : AdvertiseState
}

/**
 * Broadcasts the teacher beacon. Uses an [AdvertisingSet] so the rotating token
 * can be swapped in place every slot without stopping the advertisement.
 */
@Singleton
class BleAdvertiser @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val adapter
        get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private val _state = MutableStateFlow<AdvertiseState>(AdvertiseState.Idle)
    val state: StateFlow<AdvertiseState> = _state.asStateFlow()

    private var advertisingSet: AdvertisingSet? = null
    private var callback: AdvertisingSetCallback? = null

    @SuppressLint("MissingPermission")
    fun start(frame: ByteArray) {
        stop()
        val adapter = adapter
        if (adapter == null || !adapter.isEnabled) {
            _state.value = AdvertiseState.Failed(REASON_BLUETOOTH_OFF)
            return
        }
        val advertiser = adapter.bluetoothLeAdvertiser
        if (advertiser == null || !adapter.isMultipleAdvertisementSupported) {
            _state.value = AdvertiseState.Unsupported
            return
        }
        val parameters = AdvertisingSetParameters.Builder()
            // Legacy PDUs are understood by every BLE 4.x scanner.
            .setLegacyMode(true)
            .setConnectable(false)
            .setScannable(false)
            .setInterval(AdvertisingSetParameters.INTERVAL_LOW)
            .setTxPowerLevel(AdvertisingSetParameters.TX_POWER_HIGH)
            .build()
        val cb = object : AdvertisingSetCallback() {
            override fun onAdvertisingSetStarted(set: AdvertisingSet?, txPower: Int, status: Int) {
                if (callback !== this) return
                if (status == ADVERTISE_SUCCESS && set != null) {
                    advertisingSet = set
                    _state.value = AdvertiseState.Advertising
                } else {
                    callback = null
                    _state.value = if (status == ADVERTISE_FAILED_FEATURE_UNSUPPORTED) {
                        AdvertiseState.Unsupported
                    } else {
                        AdvertiseState.Failed(status)
                    }
                }
            }

            override fun onAdvertisingDataSet(set: AdvertisingSet?, status: Int) {
                if (callback === this && status != ADVERTISE_SUCCESS) {
                    _state.value = AdvertiseState.Failed(status)
                }
            }

            override fun onAdvertisingSetStopped(set: AdvertisingSet?) {
                if (callback === this) _state.value = AdvertiseState.Idle
            }
        }
        callback = cb
        _state.value = AdvertiseState.Starting
        try {
            advertiser.startAdvertisingSet(parameters, data(frame), null, null, null, cb)
        } catch (_: SecurityException) {
            callback = null
            _state.value = AdvertiseState.Failed(REASON_NO_PERMISSION)
        } catch (_: Exception) {
            callback = null
            _state.value = AdvertiseState.Failed(REASON_UNKNOWN)
        }
    }

    /** Swaps the advertised frame (new token) without restarting. */
    @SuppressLint("MissingPermission")
    fun update(frame: ByteArray) {
        val set = advertisingSet
        if (set == null) {
            if (callback == null) start(frame)
            return
        }
        try {
            set.setAdvertisingData(data(frame))
        } catch (_: Exception) {
            start(frame)
        }
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        val cb = callback
        callback = null
        advertisingSet = null
        if (cb != null) {
            try {
                adapter?.bluetoothLeAdvertiser?.stopAdvertisingSet(cb)
            } catch (_: Exception) {
            }
        }
        _state.value = AdvertiseState.Idle
    }

    private fun data(frame: ByteArray): AdvertiseData =
        AdvertiseData.Builder()
            .addServiceData(ParcelUuid(BleProtocol.SERVICE_UUID), frame)
            .setIncludeDeviceName(false)
            .setIncludeTxPowerLevel(false)
            .build()

    companion object {
        const val REASON_BLUETOOTH_OFF = -1
        const val REASON_NO_PERMISSION = -2
        const val REASON_UNKNOWN = -3
    }
}

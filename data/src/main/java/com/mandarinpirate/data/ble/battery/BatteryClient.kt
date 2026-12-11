package com.mandarinpirate.data.ble.battery

import android.util.Log
import com.mandarinpirate.data.ble.PineTimeProfile
import com.mandarinpirate.data.ble.gatt.GattPort
import com.mandarinpirate.data.ble.gatt.GattResult
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch

private const val TAG = "BatteryClient"

class BatteryClient(private val gattPort: GattPort) {

    /** Battery percentage: the current value at once, then every change. Works while collected. */
    fun levels(): Flow<Int> = channelFlow {
        val service = PineTimeProfile.BATTERY_SERVICE_UUID
        val characteristic = PineTimeProfile.BATTERY_LEVEL_UUID

        // UNDISPATCHED: the subscription is registered and enabled before the read below
        launch(start = CoroutineStart.UNDISPATCHED) {
            gattPort.notifications(service, characteristic).collect { value ->
                parse(value)?.let { send(it) }
            }
        }

        when (val result = gattPort.read(service, characteristic)) {
            is GattResult.Success -> parse(result.value)?.let { send(it) }
            else -> Log.w(TAG, "Reading the battery level failed: $result")
        }
    }

    private fun parse(value: ByteArray): Int? =
        value.firstOrNull()?.let { (it.toInt() and 0xFF).coerceIn(0, 100) }
}

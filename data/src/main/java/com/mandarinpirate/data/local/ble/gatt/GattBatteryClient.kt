package com.mandarinpirate.data.local.ble.gatt

import java.util.UUID

class GattBatteryClient(private val gattClient: GattClient) {
    suspend fun getPercentage(): Int {
        val value = gattClient.readCharacteristic(batteryServiceUuid, batteryLevelUuid)
        return value[0].toInt() and 0xFF
    }

    private val batteryServiceUuid = UUID.fromString(
        "0000180f-0000-1000-8000-00805f9b34fb"
    )

    private val batteryLevelUuid = UUID.fromString(
        "00002a19-0000-1000-8000-00805f9b34fb"
    )

}
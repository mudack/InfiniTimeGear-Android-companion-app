package com.mandarinpirate.data.local.ble.gatt

import android.bluetooth.BluetoothGattCharacteristic
import java.util.UUID

interface GattClient {
    suspend fun readCharacteristic(serviceUUID: UUID, characteristicUUID: UUID): ByteArray
    suspend fun writeCharacteristic(characteristic: BluetoothGattCharacteristic)
//    suspend fun writeCharacteristic(characteristic: BluetoothGattCharacteristic, value: ByteArray, valueType:Int)
}
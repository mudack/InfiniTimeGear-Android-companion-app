package com.mandarinpirate.data.local.ble.gatt

import android.bluetooth.BluetoothGattCharacteristic

interface GattClient {
    suspend fun readCharacteristic(characteristic: BluetoothGattCharacteristic): ByteArray
    suspend fun writeCharacteristic(characteristic: BluetoothGattCharacteristic)
//    suspend fun writeCharacteristic(characteristic: BluetoothGattCharacteristic, value: ByteArray, valueType:Int)
}
package com.mandarinpirate.data.local.ble.gatt

import android.bluetooth.BluetoothGattCharacteristic
import com.mandarinpirate.data.local.ble.models.EnableGattNotificationStates
import java.util.UUID

interface GattClient {
    suspend fun readCharacteristic(serviceUUID: UUID, characteristicUUID: UUID): ByteArray
    suspend fun writeCharacteristic(characteristic: BluetoothGattCharacteristic, value: ByteArray, writeType:Int)

    suspend fun enableNotifications(
        serviceUUID: UUID,
        characteristicUUID: UUID,
        descriptorUUID: UUID
    ): EnableGattNotificationStates

//    suspend fun writeCharacteristic(characteristic: BluetoothGattCharacteristic, value: ByteArray, valueType:Int)
}
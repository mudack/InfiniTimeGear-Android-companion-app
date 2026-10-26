package com.mandarinpirate.data.local.ble.compat

import android.Manifest
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.os.Build
import androidx.annotation.RequiresPermission

@RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
fun BluetoothGatt.compatWriteCharacteristic(
    characteristic: BluetoothGattCharacteristic,
    value: ByteArray,
    writeType: Int
): BluetoothStatusCodes =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) { //todo research about how to use not deprecated func to writeCharacteristics
        val codeResult = this.writeCharacteristic(characteristic, value, writeType)
        BluetoothStatusCodes.fromCode(codeResult)
    } else {
        characteristic.writeType = writeType
        @Suppress("DEPRECATION")
        characteristic.value = value
        @Suppress("DEPRECATION")
        val isSuccessful = this.writeCharacteristic(characteristic)
        if (isSuccessful) BluetoothStatusCodes.SUCCESS
        else BluetoothStatusCodes.UNKNOWN_ERROR
    }


@RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
fun BluetoothGatt.compatWriteDescriptor(
    descriptor: BluetoothGattDescriptor,
    value: ByteArray
): BluetoothStatusCodes {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val codeResult = writeDescriptor(descriptor, value)
        BluetoothStatusCodes.fromCode(codeResult)
    } else {
        @Suppress("DEPRECATION")
        descriptor.value = value

        @Suppress("DEPRECATION")
        val isSuccessful = writeDescriptor(descriptor)
        if (isSuccessful) BluetoothStatusCodes.SUCCESS
        else BluetoothStatusCodes.UNKNOWN_ERROR
    }
}

abstract class CompatBluetoothGattCallback : BluetoothGattCallback() {


    /**
     *
     * */
    abstract fun onCharacteristicChangedCompat(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray
    )

    override fun onCharacteristicChanged(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray
    ) {
        onCharacteristicChangedCompat(
            gatt, characteristic, value
        )
    }

    @Deprecated("Deprecated in Java")
    override fun onCharacteristicChanged(
        _gatt: BluetoothGatt?,
        characteristic: BluetoothGattCharacteristic?
    ) {
        val gatt = _gatt ?: return
        @Suppress("DEPRECATION")
        val value = characteristic?.value ?: return

        onCharacteristicChangedCompat(
            gatt, characteristic, value.copyOf()
        )
    }

    /**
     *
     * */
    abstract fun onCharacteristicReadCompat(
        characteristic: BluetoothGattCharacteristic?,
        value: ByteArray?,
        status: Int,
        isDeprecatedCallback: Boolean
    )

    override fun onCharacteristicRead(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray,
        status: Int
    ) {
        onCharacteristicReadCompat(characteristic, value, status, false)
    }

    @Deprecated("Deprecated in Java")
    override fun onCharacteristicRead(
        gatt: BluetoothGatt?,
        characteristic: BluetoothGattCharacteristic?,
        status: Int
    ) {
        val value = if (status == BluetoothGatt.GATT_SUCCESS) {
            @Suppress("DEPRECATION")
            characteristic?.value?.copyOf()
        } else {
            null
        }
        onCharacteristicReadCompat(characteristic, value, status, true)
    }
}


//fun BluetoothGatt.utilWriteDescriptor(){
//    this.setCharacteristicNotification()
//    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
//        gatt.writeDescriptor(
//            descriptor,
//            value
//        ) == BluetoothStatusCodes.SUCCESS
//    } else {
//        @Suppress("DEPRECATION")
//        descriptor.value = value
//
//        @Suppress("DEPRECATION")
//        gatt.writeDescriptor(descriptor)
//    }
//}
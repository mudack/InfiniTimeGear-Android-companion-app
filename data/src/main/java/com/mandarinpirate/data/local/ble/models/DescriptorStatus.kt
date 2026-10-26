package com.mandarinpirate.data.local.ble.models

import android.bluetooth.BluetoothGattDescriptor

data class DescriptorStatus(
    val descriptor: BluetoothGattDescriptor?,
    val status: Int
)
package com.mandarinpirate.pinetimegear

import android.bluetooth.BluetoothManager
import android.content.Context
import com.mandarinpirate.data.local.ble.connection.SingleDeviceBleConnectionController
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject
import jakarta.inject.Singleton

/**
 * this holder need to have only one instance of ConnectionController
 * and be able to provide it under different interfaces
 * */
@Singleton
class BleConnectionControllerHolder @Inject constructor(
    @ApplicationContext context: Context,
    bluetoothManager: BluetoothManager
) {
    val instance = SingleDeviceBleConnectionController(bluetoothManager.adapter, context, BuildConfig.DEBUG)
}
package com.mandarinpirate.domain

import com.mandarinpirate.domain.models.BluetoothDevice
import com.mandarinpirate.domain.models.ServiceStartResult

interface BleServiceManager {
    fun startService(device: BluetoothDevice): ServiceStartResult
    fun stopService()
    fun hasBluetoothPermission(): Boolean
}
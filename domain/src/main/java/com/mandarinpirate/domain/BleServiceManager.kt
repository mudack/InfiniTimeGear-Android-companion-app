package com.mandarinpirate.domain

import com.mandarinpirate.domain.models.AutoConnectResult
import com.mandarinpirate.domain.models.BluetoothDevice
import com.mandarinpirate.domain.models.ServiceStartResult

interface BleServiceManager {
    fun startService(device: BluetoothDevice): ServiceStartResult
    fun stopService()
    fun hasBluetoothPermission(): Boolean

    /**
     * The single entry point of auto-connecting: for the "Watch" screen, the CDM wake-up and the
     * restart of the service by the system. If [expectedMacAddress] is given and does not match the
     * saved watch (case-insensitive), returns [AutoConnectResult.NoSavedWatch].
     */
    suspend fun autoConnectSavedWatch(expectedMacAddress: String? = null): AutoConnectResult
}
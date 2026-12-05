package com.mandarinpirate.domain.repos

import com.mandarinpirate.domain.models.BluetoothDevice

interface PreferencesStoreRepo {
    suspend fun getIsItFirstAppStart(): Boolean
    suspend fun setFirstAppStartFalse()

    suspend fun getSavedDevice(): BluetoothDevice?
    suspend fun clearSavedDevice()
    suspend fun saveDevice(device: BluetoothDevice)

    /** `true` means the user pressed "Disconnect" themselves, so auto-connecting is not allowed. */
    suspend fun getIsManuallyDisconnected(): Boolean
    suspend fun setManuallyDisconnected(value: Boolean)
}
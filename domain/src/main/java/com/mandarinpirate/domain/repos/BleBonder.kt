package com.mandarinpirate.domain.repos

import com.mandarinpirate.domain.models.BluetoothDevice
import com.mandarinpirate.domain.models.BondResult

interface BleBonder {
    /**
     * Pairs with the device and waits for the pairing to finish (Android shows the code input
     * window itself). Throws nothing but CancellationException; cancelling the coroutine stops
     * the waiting.
     */
    suspend fun bond(macAddress: String): BondResult

    /**
     * Paired devices that are PineTime watches. Other paired devices (headphones, a car) are left
     * out: the app must never unpair them.
     */
    fun bondedWatches(): List<BluetoothDevice>

    /** Whether the device is paired in the system. */
    fun isBonded(macAddress: String): Boolean

    /**
     * Removes the pairing and waits until it is removed. Uses a hidden API through reflection;
     * if the reflection breaks, the exception is thrown on purpose.
     */
    suspend fun removeBond(macAddress: String)
}

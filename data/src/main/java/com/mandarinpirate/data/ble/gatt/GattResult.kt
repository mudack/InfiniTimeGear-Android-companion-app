package com.mandarinpirate.data.ble.gatt

/** Outcome of a [GattPort] operation. */
sealed interface GattResult<out T> {
    data class Success<T>(val value: T) : GattResult<T>

    /** The connection is not in the ConnectedAndReady state. */
    data object NotReady : GattResult<Nothing>

    /** The service or characteristic is absent on the device. */
    data object NotSupported : GattResult<Nothing>

    /** GATT status reported by Nordic, timeouts included. */
    data class Failed(val status: Int) : GattResult<Nothing>
}

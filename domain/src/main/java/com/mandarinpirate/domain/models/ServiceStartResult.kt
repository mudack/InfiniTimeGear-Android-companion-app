package com.mandarinpirate.domain.models

sealed interface ServiceStartResult {
    /** The service was asked to start. */
    data object Started : ServiceStartResult

    /** BLUETOOTH_CONNECT is not granted, so the service was not started. */
    data object MissingBluetoothPermission : ServiceStartResult
}

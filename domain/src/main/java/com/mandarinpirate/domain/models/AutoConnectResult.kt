package com.mandarinpirate.domain.models

sealed interface AutoConnectResult {
    /** The connection service was asked to start. */
    data object Started : AutoConnectResult

    /** There is no saved watch, or it is not the expected one. */
    data object NoSavedWatch : AutoConnectResult

    /** The user pressed "Disconnect" themselves. */
    data object ManuallyDisconnected : AutoConnectResult

    /** A connection is already in progress or established. */
    data object AlreadyActive : AutoConnectResult

    /** BLUETOOTH_CONNECT is not granted; everything else allows connecting. */
    data object MissingPermission : AutoConnectResult
}

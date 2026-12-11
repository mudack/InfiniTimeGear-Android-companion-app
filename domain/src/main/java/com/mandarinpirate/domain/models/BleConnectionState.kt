package com.mandarinpirate.domain.models

sealed interface BleConnectionState {
    data object Disconnected : BleConnectionState
    data object Connecting : BleConnectionState

    /** Reached only after the services are discovered and all subscriptions are restored. */
    data object ConnectedAndReady : BleConnectionState
    data object Reconnecting : BleConnectionState
    data object WaitingForBluetooth : BleConnectionState
    data class Failed(val reason: FailureReason) : BleConnectionState
}

enum class FailureReason {
    /** The device lacks the required services (it is not a PineTime). */
    NOT_SUPPORTED,

    /** The retries of the first connection are exhausted while reconnect is disabled. */
    UNREACHABLE,

    /**
     * The subscription to notifications could not be restored several reconnects in a row,
     * auto-reconnecting is stopped.
     */
    SUBSCRIPTION_FAILED,

    /** Everything else. */
    UNKNOWN
}

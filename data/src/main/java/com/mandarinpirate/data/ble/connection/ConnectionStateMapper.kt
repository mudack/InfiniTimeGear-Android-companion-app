package com.mandarinpirate.data.ble.connection

import com.mandarinpirate.domain.models.BleConnectionState
import com.mandarinpirate.domain.models.FailureReason
import no.nordicsemi.android.ble.ktx.state.ConnectionState
import no.nordicsemi.android.ble.ktx.state.ConnectionState.Disconnected.Reason

/** Everything besides Nordic's state that defines the app's connection state. */
data class ConnectionContext(
    /** connect() was called and disconnect() has not been called yet. */
    val hasTarget: Boolean = false,
    val reconnectEnabled: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    /** ConnectedAndReady was already reached since connect(). */
    val wasReadyInThisSession: Boolean = false,
    val userRequestedDisconnect: Boolean = false,
    val resubscribeFailed: Boolean = false,
    /** Subscription failures in a row since the last ConnectedAndReady. */
    val resubscribeFailureCount: Int = 0,
    /** Too many subscription failures in a row: reconnecting is stopped until connect(). */
    val resubscribeGaveUp: Boolean = false,
)

object ConnectionStateMapper {

    fun map(state: ConnectionState, context: ConnectionContext): BleConnectionState = when {
        !context.hasTarget || context.userRequestedDisconnect -> BleConnectionState.Disconnected
        context.resubscribeGaveUp -> BleConnectionState.Failed(FailureReason.SUBSCRIPTION_FAILED)
        !context.bluetoothEnabled -> BleConnectionState.WaitingForBluetooth
        else -> when (state) {
            ConnectionState.Ready -> BleConnectionState.ConnectedAndReady

            ConnectionState.Connecting, ConnectionState.Initializing ->
                if (context.wasReadyInThisSession || context.resubscribeFailed) {
                    BleConnectionState.Reconnecting
                } else {
                    BleConnectionState.Connecting
                }

            ConnectionState.Disconnecting ->
                if (context.reconnectEnabled) {
                    BleConnectionState.Reconnecting
                } else {
                    BleConnectionState.Disconnected
                }

            is ConnectionState.Disconnected -> mapDisconnected(state.reason, context)
        }
    }

    private fun mapDisconnected(reason: Reason, context: ConnectionContext): BleConnectionState =
        when {
            reason == Reason.NOT_SUPPORTED ->
                BleConnectionState.Failed(FailureReason.NOT_SUPPORTED)

            context.reconnectEnabled -> BleConnectionState.Reconnecting
            reason == Reason.LINK_LOSS || reason == Reason.TIMEOUT ->
                BleConnectionState.Failed(FailureReason.UNREACHABLE)

            else -> BleConnectionState.Failed(FailureReason.UNKNOWN)
        }
}

package com.mandarinpirate.data.ble.gatt

import kotlinx.coroutines.flow.Flow
import java.util.UUID

/** Narrow access to the GATT attributes of the connected watch. */
interface GattPort {

    /** Reads the current value of the characteristic. Never throws, except on cancellation. */
    suspend fun read(service: UUID, characteristic: UUID): GattResult<ByteArray>

    /**
     * Writes [data] to the characteristic, with or without a response from the device.
     * Never throws, except on cancellation.
     */
    suspend fun write(
        service: UUID,
        characteristic: UUID,
        data: ByteArray,
        withResponse: Boolean = true
    ): GattResult<Unit>

    /** Answers by the results of the latest service discovery; false without a connection. */
    fun hasCharacteristic(service: UUID, characteristic: UUID): Boolean

    /**
     * Cold flow of the characteristic's notifications. The subscription is active while the flow
     * is being collected and is restored automatically after a reconnect, so the client does not
     * need to track the connection state.
     */
    fun notifications(service: UUID, characteristic: UUID): Flow<ByteArray>
}

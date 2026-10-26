package com.mandarinpirate.data.local.ble.models

import java.util.UUID

data class GattNotification(
    val characteristicUUID: UUID,
    val value: ByteArray
) {

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as GattNotification

        if (characteristicUUID != other.characteristicUUID) return false
        if (!value.contentEquals(other.value)) return false

        return true
    }

    override fun hashCode(): Int {
        var result = characteristicUUID.hashCode()
        result = 31 * result + value.contentHashCode()
        return result
    }
}
package com.mandarinpirate.data.ble.gatt

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.UUID

data class CharacteristicKey(val service: UUID, val characteristic: UUID)

/** Thread-safe bookkeeping of the active notification subscriptions. */
class SubscriptionRegistry {

    private class Entry {
        var subscribers = 0
        val values = MutableSharedFlow<ByteArray>(
            extraBufferCapacity = BUFFER_CAPACITY,
            onBufferOverflow = BufferOverflow.DROP_OLDEST
        )
    }

    private val entries = mutableMapOf<CharacteristicKey, Entry>()

    /** @return true if this is the first subscriber of the [key]. */
    fun register(key: CharacteristicKey): Boolean = synchronized(entries) {
        val entry = entries.getOrPut(key) { Entry() }
        entry.subscribers++
        entry.subscribers == 1
    }

    /** @return true if this was the last subscriber of the [key]. */
    fun unregister(key: CharacteristicKey): Boolean = synchronized(entries) {
        val entry = entries[key] ?: return false
        entry.subscribers--
        val isLast = entry.subscribers == 0
        if (isLast) entries.remove(key)
        isLast
    }

    fun emit(key: CharacteristicKey, data: ByteArray) {
        synchronized(entries) { entries[key] }?.values?.tryEmit(data)
    }

    /** Values of a registered [key]. */
    fun values(key: CharacteristicKey): SharedFlow<ByteArray> = synchronized(entries) {
        checkNotNull(entries[key]) { "No subscribers registered for $key" }.values.asSharedFlow()
    }

    fun activeKeys(): List<CharacteristicKey> = synchronized(entries) { entries.keys.toList() }

    private companion object {
        const val BUFFER_CAPACITY = 64
    }
}

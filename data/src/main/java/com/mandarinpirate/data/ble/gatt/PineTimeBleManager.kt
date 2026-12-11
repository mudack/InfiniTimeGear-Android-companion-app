package com.mandarinpirate.data.ble.gatt

import android.annotation.SuppressLint
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.content.Context
import android.util.Log
import com.mandarinpirate.data.ble.PineTimeProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onSubscription
import no.nordicsemi.android.ble.BleManager
import no.nordicsemi.android.ble.callback.FailCallback
import no.nordicsemi.android.ble.exception.BluetoothDisabledException
import no.nordicsemi.android.ble.exception.DeviceDisconnectedException
import no.nordicsemi.android.ble.exception.InvalidRequestException
import no.nordicsemi.android.ble.exception.RequestFailedException
import no.nordicsemi.android.ble.ktx.suspend
import java.util.UUID

private const val TAG = "PineTimeBleManager"

/**
 * Connection, service discovery and state of a PineTime watch.
 *
 * Every GATT call here requires BLUETOOTH_CONNECT (Android 12+); the permission is requested on
 * the scan screen, hence the MissingPermission suppressions.
 */
class PineTimeBleManager(
    context: Context,
    private val registry: SubscriptionRegistry
) : BleManager(context), GattPort {

    @Volatile
    private var gatt: BluetoothGatt? = null

    /** True if a subscription could not be restored during the latest connection. */
    @Volatile
    var resubscribeFailed: Boolean = false
        private set

    /** True once the services are discovered: `gatt` is set before initialize() and cleared on invalidation. */
    private val areServicesDiscovered: Boolean
        get() = gatt != null

    override fun log(priority: Int, message: String) {
        Log.println(priority, TAG, message)
    }

    override fun isRequiredServiceSupported(gatt: BluetoothGatt): Boolean {
        resubscribeFailed = false
        val isSupported = gatt.getService(PineTimeProfile.DFU_SERVICE_UUID) != null
        if (isSupported) this.gatt = gatt
        return isSupported
    }

    override fun onServicesInvalidated() {
        gatt = null
    }

    @SuppressLint("MissingPermission") // requested on the scan screen
    override fun initialize() {
        registry.activeKeys().forEach { key ->
            val characteristic = findCharacteristic(key.service, key.characteristic)
            if (characteristic == null) {
                log(Log.WARN, "No characteristic ${key.characteristic}, subscription skipped")
                return@forEach
            }
            listen(key, characteristic)
            enableNotifications(characteristic)
                .fail { _, status -> onResubscribeFailed(key, status) }
                .enqueue()
        }
    }

    @SuppressLint("MissingPermission") // requested on the scan screen
    override suspend fun read(service: UUID, characteristic: UUID): GattResult<ByteArray> =
        execute(service, characteristic) { target ->
            readCharacteristic(target).suspend().value ?: ByteArray(0)
        }

    @SuppressLint("MissingPermission") // requested on the scan screen
    override suspend fun write(
        service: UUID,
        characteristic: UUID,
        data: ByteArray,
        withResponse: Boolean
    ): GattResult<Unit> = execute(service, characteristic) { target ->
        val writeType = if (withResponse) {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        }
        writeCharacteristic(target, data, writeType).suspend()
        Unit
    }

    override fun hasCharacteristic(service: UUID, characteristic: UUID): Boolean =
        findCharacteristic(service, characteristic) != null

    override fun notifications(service: UUID, characteristic: UUID): Flow<ByteArray> = flow {
        val key = CharacteristicKey(service, characteristic)
        val isFirst = registry.register(key)
        try {
            val values = registry.values(key)
            // Enable only once the collector is attached, so that no value is lost.
            // A subscription made before the services are discovered is picked up by initialize();
            // after that it is enabled right away, and Nordic's queue runs it after the requests of
            // initialize(). So no window is left. A subscription registered exactly between setting
            // `gatt` and the snapshot of activeKeys() is enabled twice: harmless, the callback is
            // replaced and the CCCD is written again.
            emitAll(values.onSubscription { if (isFirst && areServicesDiscovered) enable(key) })
        } finally {
            if (registry.unregister(key) && areServicesDiscovered) disable(key)
        }
    }

    private suspend fun <T> execute(
        service: UUID,
        characteristic: UUID,
        operation: suspend (BluetoothGattCharacteristic) -> T
    ): GattResult<T> {
        if (!isReady) return GattResult.NotReady
        val target = findCharacteristic(service, characteristic) ?: return GattResult.NotSupported
        return try {
            GattResult.Success(operation(target))
        } catch (e: RequestFailedException) {
            GattResult.Failed(e.status)
        } catch (e: DeviceDisconnectedException) {
            GattResult.NotReady
        } catch (e: BluetoothDisabledException) {
            GattResult.NotReady
        } catch (e: InvalidRequestException) {
            GattResult.NotReady
        }
    }

    private fun findCharacteristic(service: UUID, characteristic: UUID): BluetoothGattCharacteristic? =
        gatt?.getService(service)?.getCharacteristic(characteristic)

    private fun listen(key: CharacteristicKey, characteristic: BluetoothGattCharacteristic) {
        setNotificationCallback(characteristic).with { _, data ->
            data.value?.let { registry.emit(key, it) }
        }
    }

    @SuppressLint("MissingPermission") // requested on the scan screen
    private fun enable(key: CharacteristicKey) {
        val characteristic = findCharacteristic(key.service, key.characteristic)
        if (characteristic == null) {
            log(Log.WARN, "No characteristic ${key.characteristic}, subscription skipped")
            return
        }
        listen(key, characteristic)
        enableNotifications(characteristic)
            .fail { _, status ->
                log(Log.WARN, "Enabling notifications of ${key.characteristic} failed: $status")
            }
            .enqueue()
    }

    @SuppressLint("MissingPermission") // requested on the scan screen
    private fun disable(key: CharacteristicKey) {
        val characteristic = findCharacteristic(key.service, key.characteristic) ?: return
        disableNotifications(characteristic)
            .fail { _, status ->
                log(Log.WARN, "Disabling notifications of ${key.characteristic} failed: $status")
            }
            .enqueue()
    }

    @SuppressLint("MissingPermission") // requested on the scan screen
    private fun onResubscribeFailed(key: CharacteristicKey, status: Int) {
        log(Log.ERROR, "Restoring subscription to ${key.characteristic} failed: $status")
        // A lost link or a cancelled queue is not a subscription failure, and disconnect()
        // here would cancel Nordic's autoConnect.
        val isInterrupted = status == FailCallback.REASON_DEVICE_DISCONNECTED ||
                status == FailCallback.REASON_BLUETOOTH_DISABLED ||
                status == FailCallback.REASON_CANCELLED
        if (isInterrupted || resubscribeFailed) return
        resubscribeFailed = true
        disconnect().enqueue()
    }
}

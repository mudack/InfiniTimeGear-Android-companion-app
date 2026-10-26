package com.mandarinpirate.data.local.ble.gatt

import com.mandarinpirate.data.local.ble.models.EnableGattNotificationStates
import com.mandarinpirate.data.local.ble.models.GattNotification
import com.mandarinpirate.data.toJavaUUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/**
 * Before calling any method from this class outside, make sure that bluetooth connection established
 */
class GattBatteryClient(private val gattClient: GattClient) {

    private fun ByteArray.getPercentage(): Int = this[0].toInt() and 0xFF
    private fun Flow<GattNotification>.asBatteryPercentageFlow() = this
        .filter { it.characteristicUUID == BATTERY_CHARACTERISTIC_UUID.toJavaUUID()}
        .map { it.value.getPercentage() }
        .onStart { emit(readPercentage()) }

    suspend fun readPercentage(): Int {
        val value = gattClient.readCharacteristic(
            BATTERY_SERVICE_UUID.toJavaUUID(),
            BATTERY_CHARACTERISTIC_UUID.toJavaUUID()
        )
        return value.getPercentage()
    }
    suspend fun subscribeOnPercentageNotification(): Flow<Int>? {
        val status = gattClient.enableNotifications(
            BATTERY_SERVICE_UUID.toJavaUUID(),
            BATTERY_CHARACTERISTIC_UUID.toJavaUUID(),
            BATTERY_NOTIFICATION_DESCRIPTOR_UUID.toJavaUUID()
        )

        when (status) { //todo finish the exceptions
            is EnableGattNotificationStates.NoDescriptorWithTheGivenUUIDWasFound -> println("GattBatteryClient subscribeOnPercentageNotification NoDescriptorWithTheGivenUUIDWasFound ${status.givenUUID}")
            EnableGattNotificationStates.RequestedNotificationStatusSetFailure -> println("GattBatteryClient subscribeOnPercentageNotification RequestedNotificationStatusSetFailure")
            is EnableGattNotificationStates.Success -> {
                return status.notificationFlow.asBatteryPercentageFlow()
            }
            is EnableGattNotificationStates.AlreadyEnabled -> return status.notificationFlow.asBatteryPercentageFlow()
            EnableGattNotificationStates.UndefinedBehaviour -> println("GattBatteryClient subscribeOnPercentageNotification UndefinedBehaviour")
            EnableGattNotificationStates.TimeoutException -> println("GattBatteryClient subscribeOnPercentageNotification TimeoutException")
        }
        return null
    }

    companion object {
        const val BATTERY_SERVICE_UUID = "0000180f-0000-1000-8000-00805f9b34fb"

        const val BATTERY_CHARACTERISTIC_UUID = "00002a19-0000-1000-8000-00805f9b34fb"
        const val BATTERY_NOTIFICATION_DESCRIPTOR_UUID = "00002902-0000-1000-8000-00805f9b34fb"
    }

}
package com.mandarinpirate.data.local.ble.models

import kotlinx.coroutines.flow.SharedFlow
import java.util.UUID

sealed interface EnableGattNotificationStates {
    data class Success(val notificationFlow: SharedFlow<GattNotification>) : EnableGattNotificationStates
    data class AlreadyEnabled(val notificationFlow: SharedFlow<GattNotification>) : EnableGattNotificationStates

    data object RequestedNotificationStatusSetFailure: EnableGattNotificationStates
    data object UndefinedBehaviour: EnableGattNotificationStates
    data object TimeoutException: EnableGattNotificationStates
    data class NoDescriptorWithTheGivenUUIDWasFound(val givenUUID: UUID): EnableGattNotificationStates

}
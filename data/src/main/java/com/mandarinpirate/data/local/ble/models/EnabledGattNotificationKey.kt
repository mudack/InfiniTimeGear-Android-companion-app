package com.mandarinpirate.data.local.ble.models

import java.util.UUID

data class EnabledGattNotificationKey(
    val serviceUuid: UUID,
    val serviceInstanceId: Int,
    val characteristicUuid: UUID,
    val characteristicInstanceId: Int
)

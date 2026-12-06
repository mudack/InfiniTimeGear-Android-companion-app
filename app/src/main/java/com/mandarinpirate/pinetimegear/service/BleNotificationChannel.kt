package com.mandarinpirate.pinetimegear.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.mandarinpirate.pinetimegear.R

internal const val BLE_NOTIFICATION_CHANNEL_ID = "ble_connection"

/** Creating an existing channel again does nothing. */
internal fun Context.createBleNotificationChannel() {
    val channel = NotificationChannel(
        BLE_NOTIFICATION_CHANNEL_ID,
        getString(R.string.ble_notification_channel_name),
        NotificationManager.IMPORTANCE_LOW
    ).apply {
        description = getString(R.string.ble_notification_channel_description)
    }
    getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
}

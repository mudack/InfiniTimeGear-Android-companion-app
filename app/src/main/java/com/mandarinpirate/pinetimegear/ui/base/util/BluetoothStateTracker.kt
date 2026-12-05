package com.mandarinpirate.pinetimegear.ui.base.util

import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/** Reports Bluetooth being turned on and off while in the composition */
@Composable
fun BluetoothStateTracker(
    onEnabled: () -> Unit = {},
    onDisabled: () -> Unit = {}
) {
    val context = LocalContext.current
    val currentOnEnabled by rememberUpdatedState(onEnabled)
    val currentOnDisabled by rememberUpdatedState(onDisabled)
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)) {
                    BluetoothAdapter.STATE_ON -> currentOnEnabled()
                    BluetoothAdapter.STATE_OFF -> currentOnDisabled()
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            context.unregisterReceiver(receiver)
        }
    }
}

package com.mandarinpirate.pinetimegear.ui.base.util

import android.app.Activity
import android.bluetooth.le.ScanFilter
import android.companion.AssociationRequest
import android.companion.BluetoothLeDeviceFilter
import android.companion.CompanionDeviceManager
import android.content.Context
import android.content.IntentSender
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

private const val TAG = "CompanionAssociator"

class CompanionAssociator internal constructor(
    private val context: Context,
    private val onFailed: State<() -> Unit>,
) {
    internal lateinit var launcher: ActivityResultLauncher<IntentSenderRequest>

    /** Shows the system window asking to associate the app with the watch at [macAddress]. */
    fun associate(macAddress: String) {
        try {
            val manager = checkNotNull(context.getSystemService(CompanionDeviceManager::class.java)) {
                "CompanionDeviceManager is not available"
            }
            val filter = BluetoothLeDeviceFilter.Builder()
                .setScanFilter(ScanFilter.Builder().setDeviceAddress(macAddress).build())
                .build()
            val request = AssociationRequest.Builder()
                .addDeviceFilter(filter)
                .setSingleDevice(true)
                .setDeviceProfile(AssociationRequest.DEVICE_PROFILE_WATCH)
                .build()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                manager.associate(request, context.mainExecutor, object : CompanionDeviceManager.Callback() {
                    override fun onAssociationPending(intentSender: IntentSender) = launch(intentSender)

                    override fun onFailure(error: CharSequence?) = fail(error)
                })
            } else {
                @Suppress("DEPRECATION") // the only API before Android 13
                manager.associate(request, object : CompanionDeviceManager.Callback() {
                    @Deprecated("Deprecated in Java")
                    override fun onDeviceFound(intentSender: IntentSender) = launch(intentSender)

                    override fun onFailure(error: CharSequence?) = fail(error)
                }, Handler(Looper.getMainLooper()))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Association request failed", e)
            onFailed.value()
        }
    }

    private fun launch(intentSender: IntentSender) {
        Log.i(TAG, "Showing the association window")
        launcher.launch(IntentSenderRequest.Builder(intentSender).build())
    }

    private fun fail(error: CharSequence?) {
        Log.w(TAG, "Association failed: $error")
        onFailed.value()
    }
}

@Composable
fun rememberCompanionAssociator(
    onAssociated: () -> Unit,
    onDenied: () -> Unit,
    onFailed: () -> Unit,
): CompanionAssociator {
    val context = LocalContext.current
    val currentOnFailed = rememberUpdatedState(onFailed)
    val associator = remember(context) { CompanionAssociator(context, currentOnFailed) }

    associator.launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        Log.i(TAG, "Association window result: ${result.resultCode}")
        when (result.resultCode) {
            Activity.RESULT_OK -> onAssociated()
            Activity.RESULT_CANCELED -> onDenied()
            else -> onFailed()
        }
    }
    return associator
}

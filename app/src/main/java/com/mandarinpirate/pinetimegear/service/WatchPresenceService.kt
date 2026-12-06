package com.mandarinpirate.pinetimegear.service

import android.companion.AssociationInfo
import android.companion.CompanionDeviceService
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import com.mandarinpirate.domain.BleServiceManager
import com.mandarinpirate.domain.models.AutoConnectResult
import dagger.hilt.android.AndroidEntryPoint
import jakarta.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

private const val TAG = "WatchPresenceService"

/** Woken by the system when the watch associated through CDM appears nearby. */
@AndroidEntryPoint
class WatchPresenceService : CompanionDeviceService() {

    @Inject
    lateinit var bleServiceManager: BleServiceManager

    @Inject
    lateinit var permissionNotifier: BlePermissionNotifier

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onDeviceAppeared(associationInfo: AssociationInfo) {
        val macAddress = associationInfo.deviceMacAddress?.toString() ?: return
        connect(macAddress)
    }

    @Deprecated("Called by the system before Android 13")
    override fun onDeviceAppeared(address: String) = connect(address)

    // Reconnecting is up to Nordic's autoConnect. The override must exist: before Android 13
    // the method is abstract.
    @Deprecated("Called by the system before Android 13")
    override fun onDeviceDisappeared(address: String) = Unit

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun connect(macAddress: String) {
        scope.launch {
            val result = bleServiceManager.autoConnectSavedWatch(expectedMacAddress = macAddress)
            Log.i(TAG, "The watch appeared, auto-connect: $result")
            if (result == AutoConnectResult.MissingPermission) permissionNotifier.showMissingPermission()
        }
    }
}

package com.mandarinpirate.pinetimegear.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.mandarinpirate.domain.BleServiceManager
import com.mandarinpirate.domain.models.AutoConnectResult
import com.mandarinpirate.domain.models.BleConnectionState
import com.mandarinpirate.domain.models.BluetoothDevice
import com.mandarinpirate.domain.models.ServiceStartResult
import com.mandarinpirate.domain.repos.BleConnector
import com.mandarinpirate.domain.repos.PreferencesStoreRepo
import javax.inject.Inject

class BleServiceManagerImpl @Inject constructor(
    private val context: Context,
    private val preferencesStoreRepo: PreferencesStoreRepo,
    private val bleConnector: BleConnector,
    private val permissionNotifier: BlePermissionNotifier
): BleServiceManager {
    override fun startService(device: BluetoothDevice): ServiceStartResult {
        if (!hasBluetoothPermission()) {
            return ServiceStartResult.MissingBluetoothPermission
        }
        ContextCompat.startForegroundService(
            context,
            BleForegroundService.createStartIntent(context, device)
        )
        permissionNotifier.cancel()
        return ServiceStartResult.Started
    }

    override fun stopService() {
        context.stopService(Intent(context, BleForegroundService::class.java))
    }

    override fun hasBluetoothPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED

    override suspend fun autoConnectSavedWatch(expectedMacAddress: String?): AutoConnectResult {
        val device = preferencesStoreRepo.getSavedDevice()
        if (device == null ||
            (expectedMacAddress != null && !device.macAddress.equals(expectedMacAddress, ignoreCase = true))
        ) {
            return AutoConnectResult.NoSavedWatch
        }
        if (preferencesStoreRepo.getIsManuallyDisconnected()) return AutoConnectResult.ManuallyDisconnected

        // don't restart a connection that is already in progress
        val state = bleConnector.connectionState.value
        val isIdle = state is BleConnectionState.Disconnected || state is BleConnectionState.Failed
        if (!isIdle) return AutoConnectResult.AlreadyActive

        return when (startService(device)) {
            ServiceStartResult.Started -> AutoConnectResult.Started
            ServiceStartResult.MissingBluetoothPermission -> AutoConnectResult.MissingPermission
        }
    }
}

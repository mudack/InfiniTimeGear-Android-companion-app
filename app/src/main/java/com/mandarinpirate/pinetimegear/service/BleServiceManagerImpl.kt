package com.mandarinpirate.pinetimegear.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.mandarinpirate.domain.BleServiceManager
import com.mandarinpirate.domain.models.BluetoothDevice
import com.mandarinpirate.domain.models.ServiceStartResult
import javax.inject.Inject

class BleServiceManagerImpl @Inject constructor(
    private val context: Context
): BleServiceManager {
    override fun startService(device: BluetoothDevice): ServiceStartResult {
        // TODO: once the service starts without the app being open (restart by the system, CDM, phone
        //  boot), post a regular notification "No Bluetooth permission. Tap to grant" when the
        //  permission is missing. Tapping it opens MainActivity with an argument, MainActivity leads
        //  to the "Watch" screen, and that screen shows the same permission dialog.
        if (!hasBluetoothPermission()) {
            return ServiceStartResult.MissingBluetoothPermission
        }
        ContextCompat.startForegroundService(
            context,
            BleForegroundService.createStartIntent(context, device)
        )
        return ServiceStartResult.Started
    }

    override fun stopService() {
        context.stopService(Intent(context, BleForegroundService::class.java))
    }

    override fun hasBluetoothPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
}

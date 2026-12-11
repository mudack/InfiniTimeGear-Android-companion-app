package com.mandarinpirate.data.ble.bond

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.mandarinpirate.data.ble.PineTimeProfile
import com.mandarinpirate.domain.models.BondResult
import com.mandarinpirate.domain.repos.BleBonder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import com.mandarinpirate.domain.models.BluetoothDevice as WatchDevice

private const val TAG = "BleBonder"

/** Gives the user time to type the code shown on the watch. */
private const val BOND_TIMEOUT_MS = 60_000L
private const val REMOVE_BOND_TIMEOUT_MS = 10_000L

class BleBonderImpl(
    private val context: Context,
    private val bluetoothManager: BluetoothManager
) : BleBonder {

    @SuppressLint("MissingPermission") // requested on the scan screen
    override suspend fun bond(macAddress: String): BondResult = try {
        // The scan has just found the watch, so the stack still knows its address type.
        val device = bluetoothManager.adapter.getRemoteDevice(macAddress)
        if (device.bondState == BluetoothDevice.BOND_BONDED) {
            BondResult.AlreadyBonded
        } else {
            withTimeoutOrNull(BOND_TIMEOUT_MS) { createBondAndAwait(device) }
                ?: BondResult.Failed.also { Log.w(TAG, "Bonding timed out") }
        }
    } catch (e: SecurityException) {
        Log.e(TAG, "BLUETOOTH_CONNECT is not granted", e)
        BondResult.Failed
    }

    // called only when the permissions are granted (requested on the scan screen)
    @SuppressLint("MissingPermission")
    override fun bondedWatches(): List<WatchDevice> =
        bluetoothManager.adapter.bondedDevices
            .filter { device ->
                // `uuids` is the system cache of the services and may be null
                PineTimeProfile.isPineTimeName(device.name) ||
                        device.uuids?.any { it.uuid == PineTimeProfile.DFU_SERVICE_UUID } == true
            }
            .map { WatchDevice(name = it.name.orEmpty(), macAddress = it.address) }

    @SuppressLint("MissingPermission") // requested on the scan screen
    override fun isBonded(macAddress: String): Boolean =
        bluetoothManager.adapter.getRemoteDevice(macAddress).bondState == BluetoothDevice.BOND_BONDED

    @SuppressLint("MissingPermission") // requested on the scan screen
    override suspend fun removeBond(macAddress: String) {
        val device = bluetoothManager.adapter.getRemoteDevice(macAddress)
        if (device.bondState != BluetoothDevice.BOND_BONDED) return

        val removed = CompletableDeferred<Unit>()
        val receiver = bondStateReceiver(device) { state ->
            if (state == BluetoothDevice.BOND_NONE) removed.complete(Unit)
        }
        registerBondStateReceiver(receiver)
        try {
            // There is no public API to remove a bond. Exceptions are deliberately not caught,
            // so that a breakage shows up in crash analytics.
            device.javaClass.getMethod("removeBond").invoke(device)
            withTimeoutOrNull(REMOVE_BOND_TIMEOUT_MS) { removed.await() }
                ?: Log.w(TAG, "Removing the bond timed out")
        } finally {
            context.unregisterReceiver(receiver)
        }
    }

    /** Reports the bond state changes of [device] only. */
    private fun bondStateReceiver(device: BluetoothDevice, onState: (Int) -> Unit) =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val changed = IntentCompat.getParcelableExtra(
                    intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java
                )
                if (changed?.address != device.address) return

                onState(intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR))
            }
        }

    // Exported, because the broadcast comes from the Bluetooth app rather than from the system process.
    private fun registerBondStateReceiver(receiver: BroadcastReceiver) {
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED),
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    @SuppressLint("MissingPermission") // requested on the scan screen
    private suspend fun createBondAndAwait(device: BluetoothDevice): BondResult {
        val result = CompletableDeferred<BondResult>()
        val receiver = bondStateReceiver(device) { state ->
            when (state) {
                BluetoothDevice.BOND_BONDED -> result.complete(BondResult.Bonded)
                BluetoothDevice.BOND_NONE -> result.complete(BondResult.Failed)
            }
        }
        // Registered before createBond() so that no event is missed.
        registerBondStateReceiver(receiver)
        return try {
            if (device.createBond()) {
                result.await().also { Log.i(TAG, "Bonding finished: $it") }
            } else {
                Log.w(TAG, "createBond() was not started")
                BondResult.Failed
            }
        } finally {
            context.unregisterReceiver(receiver)
        }
    }
}

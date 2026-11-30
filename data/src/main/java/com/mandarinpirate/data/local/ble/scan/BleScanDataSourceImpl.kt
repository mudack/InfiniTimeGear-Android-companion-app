package com.mandarinpirate.data.local.ble.scan

import com.mandarinpirate.domain.BleScanner
import com.mandarinpirate.domain.ScanStatus
import com.mandarinpirate.domain.models.BleScanFilter
import com.mandarinpirate.domain.models.BluetoothDevice
import com.mandarinpirate.domain.repos.BleScanDataSource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class BleScanDataSourceImpl(private val bleScanner: BleScanner) : BleScanDataSource {
    override fun observeBleScan(filters: List<BleScanFilter>): Flow<ScanStatus> = callbackFlow {
        try {
            bleScanner.startScan(
                    onScanResult = { _: Int, device: BluetoothDevice ->
                    trySend(ScanStatus.DeviceFound(device))
                },
                onScanFailed = { errorCode ->
                    val errorState = ScanStatus.ScanFailed.parseByCode(errorCode)
                    trySend(errorState)
                },
                filters = filters,
                onPermissionNotProvided = { notProvidedPermission: String ->
                    trySend(ScanStatus.PermissionNotProvided(notProvidedPermission))
                }
            )
        } catch (e: SafeBleScannerImpl.BleScannerException) {
            // the scan never started: report why and finish the flow instead of crashing the collector
            trySend(e.toScanStatus())
            close()
        }
        awaitClose {
            bleScanner.stopScan { notProvidedPermission: String ->
                trySend(ScanStatus.PermissionNotProvided(notProvidedPermission))
            }
        }
    }

    private fun SafeBleScannerImpl.BleScannerException.toScanStatus(): ScanStatus = when (this) {
        is SafeBleScannerImpl.BleScannerException.BluetoothIsNotEnabled -> ScanStatus.BluetoothIsNotEnabled
        is SafeBleScannerImpl.BleScannerException.BluetoothAdapterIsNotInitializedException -> ScanStatus.BluetoothIsNotAvailable
    }
}
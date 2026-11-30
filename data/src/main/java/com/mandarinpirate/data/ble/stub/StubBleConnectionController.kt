package com.mandarinpirate.data.ble.stub

import com.mandarinpirate.domain.models.BleConnectionState
import com.mandarinpirate.domain.models.BluetoothDevice
import com.mandarinpirate.domain.repos.BleConnectionController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// TODO: temporary stub until the Nordic BLE implementation is ready
class StubBleConnectionController : BleConnectionController {
    private val _connectionState = MutableStateFlow<BleConnectionState>(BleConnectionState.Disconnected)
    override val connectionState: StateFlow<BleConnectionState> = _connectionState.asStateFlow()

    override suspend fun connect(device: BluetoothDevice, reconnectEnabled: Boolean) = Unit

    override suspend fun disconnect() = Unit
}

package com.mandarinpirate.data.ble.battery

import com.mandarinpirate.domain.models.BleConnectionState
import com.mandarinpirate.domain.repos.BleConnector
import com.mandarinpirate.domain.repos.WatchBatteryRepo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class WatchBatteryRepoImpl(
    connector: BleConnector,
    client: BatteryClient
) : WatchBatteryRepo {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // When the link is lost the subscription is dropped, and after reconnecting it is made again.
    @OptIn(ExperimentalCoroutinesApi::class)
    override val batteryLevel: StateFlow<Int?> = connector.connectionState
        .flatMapLatest { state ->
            if (state == BleConnectionState.ConnectedAndReady) {
                client.levels().map<Int, Int?> { it }
            } else {
                flowOf<Int?>(null)
            }
        }
        .stateIn(scope, SharingStarted.Eagerly, null)
}

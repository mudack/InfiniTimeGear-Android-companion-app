package com.mandarinpirate.domain.repos

import kotlinx.coroutines.flow.StateFlow

interface WatchBatteryRepo {
    /**
     * Battery percentage of the connected watch; null means unknown (not connected, or not read
     * yet). The caller does not need to follow the connection.
     */
    val batteryLevel: StateFlow<Int?>
}

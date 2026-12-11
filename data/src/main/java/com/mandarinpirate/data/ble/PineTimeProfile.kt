package com.mandarinpirate.data.ble

import java.util.UUID

/** What makes a device a PineTime (InfiniTime). The only place these identifiers are declared. */
internal object PineTimeProfile {
    val DFU_SERVICE_UUID: UUID = UUID.fromString("00001530-1212-efde-1523-785feabcd123")
    val BATTERY_SERVICE_UUID: UUID = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
    val BATTERY_LEVEL_UUID: UUID = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")

    /** The advertising name of InfiniTime by default */
    const val DEFAULT_ADVERTISING_NAME = "InfiniTime"

    private val NAME_MARKERS =
        listOf("infinitime", "pinetime", "infinitime gear", "infinitimegear", "infinitime_gear")

    fun isPineTimeName(name: String?): Boolean =
        name != null && NAME_MARKERS.any { name.contains(it, ignoreCase = true) }
}

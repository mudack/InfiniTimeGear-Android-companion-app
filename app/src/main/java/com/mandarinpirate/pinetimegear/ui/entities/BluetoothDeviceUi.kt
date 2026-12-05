package com.mandarinpirate.pinetimegear.ui.entities

import com.mandarinpirate.domain.models.BluetoothDevice

private val PINETIME_NAME_MARKERS = listOf("infinitime", "pinetime", "infinitime gear", "infinitimegear", "infinitime_gear")
private const val RSSI_STRONG = -60
private const val RSSI_MEDIUM = -75
const val SIGNAL_LEVEL_MAX = 3

data class BluetoothDeviceUi(
    val name: String,
    val macAddress: String,
    val rssi: Int? = null,
) {
    val isPineTime: Boolean
        get() = PINETIME_NAME_MARKERS.any { name.contains(it, ignoreCase = true) }

    /** 0..[SIGNAL_LEVEL_MAX]; 0 when the signal strength is unknown */
    val signalLevel: Int
        get() = when {
            rssi == null -> 0
            rssi >= RSSI_STRONG -> 3
            rssi >= RSSI_MEDIUM -> 2
            else -> 1
        }

    fun toDomainBluetoothDevice(): BluetoothDevice = BluetoothDevice(
        name = this.name,
        macAddress = this.macAddress,
        rssi = this.rssi,
    )

    companion object {
        fun getNullObject(): BluetoothDeviceUi = BluetoothDeviceUi("null", "null")
        fun fromDomain(device: BluetoothDevice) = BluetoothDeviceUi(
            name = device.name,
            macAddress = device.macAddress,
            rssi = device.rssi,
        )
    }

    override fun equals(other: Any?): Boolean {
        if (other is BluetoothDeviceUi) {
            return macAddress.equals(other.macAddress)
        }
        return false
    }

    override fun hashCode(): Int {
        return macAddress.hashCode()
    }
}

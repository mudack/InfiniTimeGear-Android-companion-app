package com.mandarinpirate.data.local.ble.compat

enum class BluetoothStatusCodes(val code: Int) {
    SUCCESS(0),
    MISSING_PERMISSION(6),
    SERVICE_NOT_BOUND(9),
    ERROR_GATT_WRITE_NOT_ALLOWED(200),
    ERROR_GATT_WRITE_REQUEST_BUSY(201),
    UNKNOWN_ERROR(Int.MAX_VALUE);

    companion object {
        fun fromCode(code: Int): BluetoothStatusCodes =
            entries.firstOrNull { it.code == code }
                ?: UNKNOWN_ERROR
    }
}
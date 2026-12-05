package com.mandarinpirate.domain.repos

/**
 * Association of the app with a watch through CompanionDeviceManager. Requesting an association
 * lives in the UI layer, because it needs a system window launched from an Activity.
 */
interface CompanionRepo {
    suspend fun isAssociated(macAddress: String): Boolean
    suspend fun disassociate(macAddress: String)
}

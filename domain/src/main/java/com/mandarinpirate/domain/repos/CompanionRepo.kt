package com.mandarinpirate.domain.repos

/**
 * Association of the app with a watch through CompanionDeviceManager. Requesting an association
 * lives in the UI layer, because it needs a system window launched from an Activity.
 */
interface CompanionRepo {
    suspend fun isAssociated(macAddress: String): Boolean
    suspend fun disassociate(macAddress: String)

    /**
     * The system wakes the app's CompanionDeviceService when the watch appears nearby.
     * Calling it again is safe.
     */
    suspend fun startObservingPresence(macAddress: String)

    /** Stops the wake-ups of [startObservingPresence]. Calling it again is safe. */
    suspend fun stopObservingPresence(macAddress: String)
}

package com.mandarinpirate.data.ble.companion

import android.companion.AssociationInfo
import android.companion.CompanionDeviceManager
import android.companion.ObservingDevicePresenceRequest
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import com.mandarinpirate.domain.repos.CompanionRepo
import kotlin.coroutines.cancellation.CancellationException

private const val TAG = "CompanionRepo"

class CompanionRepoImpl(context: Context) : CompanionRepo {

    private val manager: CompanionDeviceManager? =
        context.getSystemService(CompanionDeviceManager::class.java)

    override suspend fun isAssociated(macAddress: String): Boolean = try {
        val manager = manager
        when {
            manager == null -> false
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                manager.findAssociation(macAddress) != null

            else -> manager.hasLegacyAssociation(macAddress)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Checking the association failed", e)
        false
    }

    override suspend fun disassociate(macAddress: String) {
        try {
            val manager = manager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                manager.findAssociation(macAddress)?.let { manager.disassociate(it.id) }
            } else if (manager.hasLegacyAssociation(macAddress)) {
                @Suppress("DEPRECATION")
                manager.disassociate(macAddress.uppercase())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Disassociation failed", e)
        }
    }

    override suspend fun startObservingPresence(macAddress: String) {
        try {
            val manager = manager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                val association = manager.findAssociation(macAddress) ?: return
                manager.startObservingDevicePresence(presenceRequest(association.id))
            } else if (isAssociated(macAddress)) {
                @Suppress("DEPRECATION") // the only API before Android 16
                manager.startObservingDevicePresence(macAddress.uppercase())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Starting to observe the presence failed", e)
        }
    }

    override suspend fun stopObservingPresence(macAddress: String) {
        try {
            val manager = manager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                val association = manager.findAssociation(macAddress) ?: return
                manager.stopObservingDevicePresence(presenceRequest(association.id))
            } else if (isAssociated(macAddress)) {
                @Suppress("DEPRECATION") // the only API before Android 16
                manager.stopObservingDevicePresence(macAddress.uppercase())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Stopping to observe the presence failed", e)
        }
    }

    @RequiresApi(Build.VERSION_CODES.BAKLAVA)
    private fun presenceRequest(associationId: Int): ObservingDevicePresenceRequest =
        ObservingDevicePresenceRequest.Builder().setAssociationId(associationId).build()

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun CompanionDeviceManager.findAssociation(macAddress: String): AssociationInfo? =
        myAssociations.firstOrNull {
            it.deviceMacAddress?.toString().equals(macAddress, ignoreCase = true)
        }

    @Suppress("DEPRECATION") // the only API before Android 13
    private fun CompanionDeviceManager.hasLegacyAssociation(macAddress: String): Boolean =
        associations.any { it.equals(macAddress, ignoreCase = true) }
}

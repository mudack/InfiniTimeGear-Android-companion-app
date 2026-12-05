package com.mandarinpirate.pinetimegear.ui.base.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import com.mandarinpirate.pinetimegear.Const.URI_SCHEME_PACKAGE
import com.mandarinpirate.pinetimegear.ui.permissionGrantedHandler

/** How long a resolved dialog shows its green check before closing itself */
internal const val RESOLVED_DIALOG_VISIBLE_MS = 700L

class PermissionRequester internal constructor(
    private val context: Context,
    inProgress: MutableState<Boolean>,
) {
    internal lateinit var launcher: ActivityResultLauncher<Array<String>>

    /** true while a system dialog is on screen; settable for requests made outside of this class */
    var isRequestInProgress: Boolean by inProgress

    fun request(permissions: Array<String>) {
        isRequestInProgress = true
        launcher.launch(permissions)
    }

    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts(URI_SCHEME_PACKAGE, context.packageName, null)
        }
        context.startActivity(intent)
    }
}

/**
 * Runtime permission request. A refusal after which Android would still show the request again
 * calls neither callback.
 */
@Composable
fun rememberPermissionRequester(
    onGranted: (List<String>) -> Unit,
    onPermanentlyDenied: (List<String>) -> Unit,
): PermissionRequester {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val inProgress = remember { mutableStateOf(false) }
    val requester = remember(context) { PermissionRequester(context, inProgress) }

    requester.launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        inProgress.value = false
        permissionGrantedHandler(
            permissionMap = result,
            gratedPermissions = onGranted,
            notGrantedPermissions = { denied ->
                // After a refusal Android may still show the request once more (rationale = true).
                // Only when it won't show it anymore the permission is really DENIED -> "Open settings".
                val permanentlyDenied = denied.filterNot { permission ->
                    activity != null &&
                        ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
                }
                if (permanentlyDenied.isNotEmpty()) onPermanentlyDenied(permanentlyDenied)
            },
        )
    }
    return requester
}

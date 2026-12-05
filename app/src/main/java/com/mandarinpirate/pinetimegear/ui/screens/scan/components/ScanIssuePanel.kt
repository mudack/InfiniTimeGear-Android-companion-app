package com.mandarinpirate.pinetimegear.ui.screens.scan.components

import android.Manifest
import android.app.Activity.RESULT_OK
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.mandarinpirate.pinetimegear.ui.base.IssueDialog
import com.mandarinpirate.pinetimegear.ui.base.IssuePanel
import com.mandarinpirate.pinetimegear.ui.base.util.RESOLVED_DIALOG_VISIBLE_MS
import com.mandarinpirate.pinetimegear.ui.base.util.rememberPermissionRequester
import com.mandarinpirate.pinetimegear.ui.entities.AppIssueType
import com.mandarinpirate.pinetimegear.ui.entities.IssueMessageUI
import com.mandarinpirate.pinetimegear.ui.entities.IssuePermissionStatus
import com.mandarinpirate.pinetimegear.ui.getBluetoothPermission
import com.mandarinpirate.pinetimegear.ui.getNotGrantedPermissions
import com.mandarinpirate.pinetimegear.ui.screens.scan.ScanEvent
import com.mandarinpirate.pinetimegear.ui.screens.scan.mapIssueToDialogContent
import kotlinx.coroutines.delay

@Composable
fun ScanIssuePanel(
    modifier: Modifier = Modifier,
    issues: List<IssueMessageUI>,
    currentIssues: Set<AppIssueType>,
    openedIssue: AppIssueType?,
    sendEvent: (ScanEvent) -> Unit = {}
) {
    val context = LocalContext.current
    val permissionRequester = rememberPermissionRequester(
        onGranted = { sendEvent(ScanEvent.OnGrantedPermissions(it)) },
        onPermanentlyDenied = { sendEvent(ScanEvent.OnDeniedPermissions(it)) },
    )

    val enableBluetoothContract = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        permissionRequester.isRequestInProgress = false
        sendEvent(ScanEvent.TryToEnableBluetooth(result.resultCode == RESULT_OK))
    }

    val onPrimaryClick = { issueType: AppIssueType ->
        when (issueType) {
            AppIssueType.BluetoothIsNotEnabled -> {
                val requiredPermissionsToEnableBluetooth =
                    context.getNotGrantedPermissions(getBluetoothPermission().toList())
                if (requiredPermissionsToEnableBluetooth.isEmpty()) {
                    permissionRequester.isRequestInProgress = true
                    enableBluetoothContract.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                } else {
                    sendEvent(ScanEvent.EnablingBluetoothNoPermissionException)
                }
            }

            is AppIssueType.Permissions -> when (issueType.status) {
                // ask only for what this dialog is about, not for every permission at once
                IssuePermissionStatus.NOT_GRANTED -> permissionRequester.request(issueType.requestedPermissions())

                // Android won't show the request again: the dialog stays open and closes itself
                // once the permission is granted in settings (checked on resume)
                IssuePermissionStatus.DENIED -> permissionRequester.openAppSettings()
            }

            is AppIssueType.HardwareIssue,
            is AppIssueType.BluetoothScanIssue -> sendEvent(ScanEvent.DismissIssueDialog)
        }
    }

    IssuePanel(
        modifier = modifier,
        issues = issues,
        onIssueButtonClick = { issue -> sendEvent(ScanEvent.OpenIssueDialog(issue.type)) }
    )

    if (openedIssue != null) {
        // the same issue kind may have changed its status (NOT_GRANTED -> DENIED) while the dialog is open
        val currentIssue = currentIssues.firstOrNull { it::class == openedIssue::class }
        val isResolved = currentIssue == null

        LaunchedEffect(openedIssue::class, isResolved) {
            if (isResolved) {
                permissionRequester.isRequestInProgress = false
                delay(RESOLVED_DIALOG_VISIBLE_MS)
                sendEvent(ScanEvent.DismissIssueDialog)
            }
        }

        IssueDialog(
            content = mapIssueToDialogContent(currentIssue ?: openedIssue),
            isRequestInProgress = permissionRequester.isRequestInProgress,
            isResolved = isResolved,
            onPrimaryClick = { onPrimaryClick(currentIssue ?: openedIssue) },
            onDismiss = {
                permissionRequester.isRequestInProgress = false
                sendEvent(ScanEvent.DismissIssueDialog)
            },
        )
    }
}

private fun AppIssueType.Permissions.requestedPermissions(): Array<String> = when (this) {
    is AppIssueType.Permissions.Bluetooth -> getBluetoothPermission()
    is AppIssueType.Permissions.FineLocation -> arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    is AppIssueType.Permissions.PostNotification ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) arrayOf(Manifest.permission.POST_NOTIFICATIONS)
        else emptyArray()
}

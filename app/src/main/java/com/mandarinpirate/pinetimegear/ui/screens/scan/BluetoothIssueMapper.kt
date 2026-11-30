package com.mandarinpirate.pinetimegear.ui.screens.scan

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.mandarinpirate.pinetimegear.R
import com.mandarinpirate.pinetimegear.ui.entities.AppIssueType
import com.mandarinpirate.pinetimegear.ui.entities.IssueDialogContent
import com.mandarinpirate.pinetimegear.ui.entities.IssueMessageUI
import com.mandarinpirate.pinetimegear.ui.entities.IssuePermissionStatus

/**
 * Dialog texts for an issue. The title says what to do, not what is broken.
 * For a DENIED permission Android won't show the request again, so the main button
 * opens app settings and the dialog shows where to switch the access on.
 */
@Composable
fun mapIssueToDialogContent(issueType: AppIssueType): IssueDialogContent {
    val later = stringResource(R.string.issue_dialog_btn_later)
    val allow = stringResource(R.string.issue_dialog_btn_allow)
    val openSettings = stringResource(R.string.issue_dialog_btn_open_settings)
    val ok = stringResource(R.string.issue_dialog_btn_ok)
    val appName = stringResource(R.string.app_name)

    @Composable
    fun permission(
        status: IssuePermissionStatus,
        @DrawableRes icon: Int,
        @StringRes title: Int,
        @StringRes message: Int,
        @StringRes benefit1: Int,
        @StringRes benefit2: Int,
        @StringRes settingsPath: Int,
    ) = IssueDialogContent(
        icon = icon,
        title = stringResource(title),
        message = stringResource(message),
        benefits = listOf(stringResource(benefit1), stringResource(benefit2)),
        primaryButton = if (status == IssuePermissionStatus.DENIED) openSettings else allow,
        laterButton = later,
        settingsPath = if (status == IssuePermissionStatus.DENIED) stringResource(settingsPath, appName) else null,
    )

    @Composable
    fun scanIssue(@StringRes title: Int, @StringRes message: Int, errorCode: Int? = null) = IssueDialogContent(
        icon = R.drawable.ic_warning,
        title = if (errorCode == null) stringResource(title) else stringResource(title, errorCode),
        message = if (errorCode == null) stringResource(message) else stringResource(message, errorCode),
        benefits = emptyList(),
        primaryButton = ok,
        laterButton = null,
    )

    return when (issueType) {
        AppIssueType.BluetoothIsNotEnabled -> IssueDialogContent(
            icon = R.drawable.ic_bluetooth_disabled,
            title = stringResource(R.string.issue_dialog_bluetooth_off_title),
            message = stringResource(R.string.issue_dialog_bluetooth_off_message),
            benefits = listOf(
                stringResource(R.string.issue_dialog_benefit_find_and_connect),
                stringResource(R.string.issue_dialog_benefit_keep_in_sync),
            ),
            primaryButton = stringResource(R.string.issue_dialog_btn_turn_on),
            laterButton = later,
        )

        is AppIssueType.Permissions.Bluetooth -> permission(
            status = issueType.status,
            icon = R.drawable.ic_bluetooth,
            title = R.string.issue_dialog_bluetooth_permission_title,
            message = R.string.issue_dialog_bluetooth_permission_message,
            benefit1 = R.string.issue_dialog_benefit_find_and_connect,
            benefit2 = R.string.issue_dialog_benefit_stay_connected,
            settingsPath = R.string.issue_dialog_settings_path_nearby_devices,
        )

        is AppIssueType.Permissions.FineLocation -> permission(
            status = issueType.status,
            icon = R.drawable.ic_location,
            title = R.string.issue_dialog_location_title,
            message = R.string.issue_dialog_location_message,
            benefit1 = R.string.issue_dialog_benefit_search_nearby,
            benefit2 = R.string.issue_dialog_benefit_location_not_used,
            settingsPath = R.string.issue_dialog_settings_path_location,
        )

        is AppIssueType.Permissions.PostNotification -> permission(
            status = issueType.status,
            icon = R.drawable.ic_notifications,
            title = R.string.issue_dialog_notifications_title,
            message = R.string.issue_dialog_notifications_message,
            benefit1 = R.string.issue_dialog_benefit_background_connection,
            benefit2 = R.string.issue_dialog_benefit_status_visible,
            settingsPath = R.string.issue_dialog_settings_path_notifications,
        )

        is AppIssueType.HardwareIssue -> IssueDialogContent(
            icon = R.drawable.ic_bluetooth_disabled,
            title = stringResource(R.string.issue_dialog_no_hardware_title),
            message = stringResource(R.string.issue_dialog_no_hardware_message),
            benefits = emptyList(),
            primaryButton = ok,
            laterButton = null,
        )

        AppIssueType.BluetoothScanIssue.ApplicationRegistrationFailed -> scanIssue(
            R.string.issue_title_bluetooth_application_registration_failed,
            R.string.issue_message_application_registration_failed
        )

        AppIssueType.BluetoothScanIssue.InternalError -> scanIssue(
            R.string.issue_title_bluetooth_internal_error,
            R.string.issue_message_bluetooth_internal_error
        )

        AppIssueType.BluetoothScanIssue.OutOfHardwareResources -> scanIssue(
            R.string.issue_title_bluetooth_out_of_hardware_resources,
            R.string.issue_message_bluetooth_out_of_hardware_resources
        )

        AppIssueType.BluetoothScanIssue.ScanWithSameSettingsIsAlreadyStarted -> scanIssue(
            R.string.issue_title_bluetooth_scan_with_same_settings_is_already_started,
            R.string.issue_message_bluetooth_scan_with_same_settings_is_already_started
        )

        AppIssueType.BluetoothScanIssue.ThisAppTriesScanToFrequently -> scanIssue(
            R.string.issue_title_bluetooth_this_app_tries_scan_to_frequently,
            R.string.issue_message_bluetooth_this_app_tries_scan_to_frequently
        )

        AppIssueType.BluetoothScanIssue.PowerOptimizedScanUnsupported -> scanIssue(
            R.string.issue_title_bluetooth_power_optimized_scan_unsupported,
            R.string.issue_message_bluetooth_power_optimized_scan_unsupported
        )

        is AppIssueType.BluetoothScanIssue.UndefinedError -> scanIssue(
            R.string.issue_title_bluetooth_undefined_error,
            R.string.issue_message_bluetooth_undefined_error,
            errorCode = issueType.errorCode
        )
    }
}

@Composable
fun mapIssueTypeToIssueMessageUI( //map bluetooth issue into label, "why it's needed" line and icon
    issueType: AppIssueType
): IssueMessageUI = IssueMessageUI(
    message =
        when (issueType) {
            AppIssueType.BluetoothIsNotEnabled -> stringResource(R.string.issue_enable_bluetooth)
            AppIssueType.HardwareIssue.BLEIsNotAvailable -> stringResource(R.string.issue_ble_is_not_supported)
            AppIssueType.HardwareIssue.BluetoothIsNotAvailable -> stringResource(R.string.issue_bluetooth_is_not_supported)
            is AppIssueType.Permissions.Bluetooth -> when (issueType.status) {
                IssuePermissionStatus.NOT_GRANTED -> stringResource(R.string.issue_title_bluetooth_permission_is_not_granted)
                IssuePermissionStatus.DENIED -> stringResource(R.string.issue_title_bluetooth_permission_denied)
            }

            is AppIssueType.Permissions.FineLocation -> when (issueType.status) {
                IssuePermissionStatus.NOT_GRANTED -> stringResource(R.string.issue_title_location_permission_is_not_granted)
                IssuePermissionStatus.DENIED -> stringResource(R.string.issue_title_location_permission_denied)
            }

            is AppIssueType.Permissions.PostNotification -> when (issueType.status) {
                IssuePermissionStatus.NOT_GRANTED -> stringResource(R.string.issue_title_notification_permission_is_not_granted)
                IssuePermissionStatus.DENIED -> stringResource(R.string.issue_title_notification_permission_denied)
            }

            AppIssueType.BluetoothScanIssue.ApplicationRegistrationFailed -> stringResource(R.string.issue_title_bluetooth_application_registration_failed)
            AppIssueType.BluetoothScanIssue.InternalError -> stringResource(R.string.issue_title_bluetooth_internal_error)
            AppIssueType.BluetoothScanIssue.OutOfHardwareResources -> stringResource(R.string.issue_title_bluetooth_out_of_hardware_resources)
            AppIssueType.BluetoothScanIssue.ScanWithSameSettingsIsAlreadyStarted -> stringResource(R.string.issue_title_bluetooth_scan_with_same_settings_is_already_started)
            AppIssueType.BluetoothScanIssue.ThisAppTriesScanToFrequently -> stringResource(R.string.issue_title_bluetooth_this_app_tries_scan_to_frequently)
            AppIssueType.BluetoothScanIssue.PowerOptimizedScanUnsupported -> stringResource(R.string.issue_title_bluetooth_power_optimized_scan_unsupported)
            is AppIssueType.BluetoothScanIssue.UndefinedError -> stringResource(
                R.string.issue_title_bluetooth_undefined_error,
                issueType.errorCode
            )

        },
    reason = stringResource(
        when (issueType) {
            AppIssueType.BluetoothIsNotEnabled -> R.string.issue_reason_bluetooth_off
            is AppIssueType.HardwareIssue -> R.string.issue_reason_no_hardware
            is AppIssueType.Permissions.Bluetooth -> R.string.issue_reason_bluetooth_permission
            is AppIssueType.Permissions.FineLocation -> R.string.issue_reason_location_permission
            is AppIssueType.Permissions.PostNotification -> R.string.issue_reason_notification_permission
            is AppIssueType.BluetoothScanIssue -> R.string.issue_reason_scan_failed
        }
    ),
    icon = when (issueType) {
        AppIssueType.BluetoothIsNotEnabled -> R.drawable.ic_bluetooth_disabled
        is AppIssueType.HardwareIssue -> R.drawable.ic_bluetooth_disabled
        is AppIssueType.Permissions.Bluetooth -> R.drawable.ic_bluetooth
        is AppIssueType.Permissions.FineLocation -> R.drawable.ic_location
        is AppIssueType.Permissions.PostNotification -> R.drawable.ic_notifications
        is AppIssueType.BluetoothScanIssue -> R.drawable.ic_warning
    },
    type = issueType
)

package com.mandarinpirate.pinetimegear.ui.base

import androidx.compose.runtime.Composable
import com.mandarinpirate.pinetimegear.R
import com.mandarinpirate.pinetimegear.ui.entities.AlertDialogData
import com.mandarinpirate.pinetimegear.ui.entities.IssueDialogContent

/** Simple one-action alert (scan error, invalid device...) drawn with the same card as [IssueDialog] */
@Composable
fun IssueAlertDialog(
    alertDialogData: AlertDialogData,
    onDismissRequest: () -> Unit
) {
    IssueDialog(
        content = IssueDialogContent(
            icon = R.drawable.ic_warning,
            title = alertDialogData.title,
            message = alertDialogData.message,
            benefits = emptyList(),
            primaryButton = alertDialogData.btnText,
            laterButton = null,
        ),
        isRequestInProgress = false,
        isResolved = false,
        onPrimaryClick = alertDialogData.btnOnClick,
        onDismiss = onDismissRequest,
    )
}

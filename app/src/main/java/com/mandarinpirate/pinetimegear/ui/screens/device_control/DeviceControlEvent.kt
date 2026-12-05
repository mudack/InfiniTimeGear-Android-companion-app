package com.mandarinpirate.pinetimegear.ui.screens.device_control

sealed interface DeviceControlEffect {
    /** Storage has no saved watch: go to scanning with a cleared back stack */
    data object NoSavedWatch : DeviceControlEffect
    /** The user removed the watch: go to scanning */
    data object WatchRemoved : DeviceControlEffect
}

sealed interface DeviceControlEvent {
    data object TryToConnect : DeviceControlEvent
    /** Also used to cancel an ongoing connection */
    data object TryToDisconnect : DeviceControlEvent

    data object ShowRenameDialog : DeviceControlEvent
    data class Rename(val newName: String) : DeviceControlEvent
    data object ShowDeleteDialog : DeviceControlEvent
    data class DeleteWatch(val deleteHistory: Boolean) : DeviceControlEvent
    data object DismissDialog : DeviceControlEvent

    data object StartFindWatch : DeviceControlEvent
    data object StopFindWatch : DeviceControlEvent

    data object ConnectPermissionGranted : DeviceControlEvent
    data object ConnectPermissionPermanentlyDenied : DeviceControlEvent
    data object DismissConnectPermissionDialog : DeviceControlEvent
    /** Sent on return from the app settings */
    data class CheckConnectPermission(val isGranted: Boolean) : DeviceControlEvent
}

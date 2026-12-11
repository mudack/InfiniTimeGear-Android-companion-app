package com.mandarinpirate.pinetimegear.ui.screens.device_control

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mandarinpirate.domain.BleServiceManager
import com.mandarinpirate.domain.models.AutoConnectResult
import com.mandarinpirate.domain.models.BluetoothDevice
import com.mandarinpirate.domain.models.ServiceStartResult
import com.mandarinpirate.domain.repos.BleBonder
import com.mandarinpirate.domain.repos.BleConnector
import com.mandarinpirate.domain.repos.CompanionRepo
import com.mandarinpirate.domain.repos.PreferencesStoreRepo
import com.mandarinpirate.domain.repos.WatchBatteryRepo
import com.mandarinpirate.pinetimegear.ui.base.util.RESOLVED_DIALOG_VISIBLE_MS
import com.mandarinpirate.pinetimegear.ui.entities.IssuePermissionStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class DeviceControlViewModel @Inject constructor(
    private val preferencesStoreRepo: PreferencesStoreRepo,
    private val bleRepo: BleConnector,
    private val bleServiceManager: BleServiceManager,
    private val companionRepo: CompanionRepo,
    private val bleBonder: BleBonder,
    private val watchBatteryRepo: WatchBatteryRepo,
) : ViewModel() {
    private val _uiState = MutableStateFlow(DeviceControlState())
    val uiState: StateFlow<DeviceControlState> = _uiState.asStateFlow()

    /** One-off navigation events */
    private val _effects = MutableSharedFlow<DeviceControlEffect>()
    val effects: SharedFlow<DeviceControlEffect> = _effects.asSharedFlow()

    /** Closes the resolved permission dialog and connects */
    private var permissionResolveJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val device = preferencesStoreRepo.getSavedDevice()
            if (device == null) {
                // nothing to show here: the screen sends the user to scanning
                _effects.emit(DeviceControlEffect.NoSavedWatch)
                return@launch
            }
            val watch = WatchUi(name = device.name, macAddress = device.macAddress)
            _uiState.update { it.copy(isLoading = false, watch = watch) }

            // also turns the observing on for watches associated before this version
            companionRepo.startObservingPresence(watch.macAddress)

            when (bleServiceManager.autoConnectSavedWatch()) {
                AutoConnectResult.MissingPermission -> showConnectPermissionDialog()
                AutoConnectResult.Started,
                AutoConnectResult.NoSavedWatch,
                AutoConnectResult.ManuallyDisconnected,
                AutoConnectResult.AlreadyActive -> Unit
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            bleRepo.connectionState.collectLatest { connectionState ->
                _uiState.update { it.copy(connection = connectionState.toUiConnectionState()) }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            watchBatteryRepo.batteryLevel.collect { level ->
                _uiState.update {
                    it.copy(
                        // the battery service does not report the charging state
                        battery = level?.let { percent ->
                            BatteryUi(
                                percent = percent,
                                updatedAtMillis = System.currentTimeMillis(),
                                isCharging = false,
                            )
                        }
                    )
                }
            }
        }
    }

    fun sendEvent(event: DeviceControlEvent) {
        when (event) {
            DeviceControlEvent.TryToConnect -> {
                val watch = uiState.value.watch ?: return
                viewModelScope.launch(Dispatchers.IO) {
                    preferencesStoreRepo.setManuallyDisconnected(false)
                    startConnectionService(watch)
                }
            }

            DeviceControlEvent.TryToDisconnect -> viewModelScope.launch(Dispatchers.IO) {
                preferencesStoreRepo.setManuallyDisconnected(true)
                bleServiceManager.stopService()
            }

            DeviceControlEvent.ConnectPermissionGranted -> resolveConnectPermission()

            is DeviceControlEvent.CheckConnectPermission -> if (event.isGranted) resolveConnectPermission()

            DeviceControlEvent.ConnectPermissionPermanentlyDenied ->
                _uiState.update { it.copy(connectPermission = IssuePermissionStatus.DENIED) }

            DeviceControlEvent.DismissConnectPermissionDialog -> {
                permissionResolveJob?.cancel()
                _uiState.update { it.copy(connectPermission = null, isConnectPermissionResolved = false) }
            }

            DeviceControlEvent.ShowRenameDialog -> _uiState.update { it.copy(dialog = DeviceControlDialog.Rename) }
            is DeviceControlEvent.Rename -> _uiState.update { state ->
                // TODO(storage): the local name lives only in memory; persist it (e.g. PreferencesStoreRepo)
                val newName = event.newName.trim()
                state.copy(
                    dialog = null,
                    watch = if (newName.isEmpty()) state.watch else state.watch?.copy(name = newName),
                )
            }

            DeviceControlEvent.ShowDeleteDialog -> _uiState.update { it.copy(dialog = DeviceControlDialog.Delete) }
            is DeviceControlEvent.DeleteWatch ->
                if (bleServiceManager.hasBluetoothPermission()) deleteWatch(event.deleteHistory)
                else requestDeletePermission(event.deleteHistory)

            DeviceControlEvent.DismissDialog -> _uiState.update { it.copy(dialog = null) }

            DeviceControlEvent.StartFindWatch -> {
                // TODO(ble): send a "find me" signal to the watch (e.g. a fake incoming call via ANS)
                _uiState.update { it.copy(isFindWatchSheetVisible = true) }
            }

            DeviceControlEvent.StopFindWatch -> {
                // TODO(ble): stop the "find me" signal on the watch
                _uiState.update { it.copy(isFindWatchSheetVisible = false) }
            }
        }
    }

    private fun startConnectionService(watch: WatchUi) {
        // the saved device is what the service connects to; only name+MAC are needed
        val device = BluetoothDevice(name = watch.name, macAddress = watch.macAddress)
        when (bleServiceManager.startService(device)) {
            ServiceStartResult.Started -> Unit
            ServiceStartResult.MissingBluetoothPermission -> showConnectPermissionDialog()
        }
    }

    private fun showConnectPermissionDialog() {
        _uiState.update {
            it.copy(
                // a DENIED status stays: Android won't show the request again
                connectPermission = it.connectPermission ?: IssuePermissionStatus.NOT_GRANTED,
                isConnectPermissionResolved = false,
                permissionPurpose = PermissionPurpose.CONNECT,
            )
        }
    }

    private fun deleteWatch(deleteHistory: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            bleServiceManager.stopService()
            uiState.value.watch?.let {
                companionRepo.stopObservingPresence(it.macAddress)
                companionRepo.disassociate(it.macAddress)
                // Only SecurityException (the permission is gone) is caught, as a safety net. Anything
                // else means the reflection broke, and the app must crash.
                try {
                    bleBonder.removeBond(it.macAddress)
                } catch (e: SecurityException) {
                    requestDeletePermission(deleteHistory)
                    return@launch
                }
            }
            preferencesStoreRepo.clearSavedDevice()
            // TODO(storage): if deleteHistory, delete stored data history (no history storage yet)
            _uiState.update { it.copy(dialog = null, watch = null) }
            _effects.emit(DeviceControlEffect.WatchRemoved)
        }
    }

    private fun requestDeletePermission(deleteHistory: Boolean) {
        // a pending close of the resolved dialog must not hide the new one
        permissionResolveJob?.cancel()
        _uiState.update {
            it.copy(
                dialog = null,
                connectPermission = it.connectPermission ?: IssuePermissionStatus.NOT_GRANTED,
                isConnectPermissionResolved = false,
                permissionPurpose = PermissionPurpose.DELETE,
                pendingDeleteHistory = deleteHistory,
            )
        }
    }

    private fun resolveConnectPermission() {
        val state = _uiState.value
        if (state.connectPermission == null || state.isConnectPermissionResolved) return

        // act right away: closing the dialog during the check mark must not cancel the action
        when (state.permissionPurpose) {
            PermissionPurpose.CONNECT -> state.watch?.let(::startConnectionService)
            PermissionPurpose.DELETE -> deleteWatch(state.pendingDeleteHistory)
        }

        _uiState.update { it.copy(isConnectPermissionResolved = true) }
        permissionResolveJob = viewModelScope.launch {
            delay(RESOLVED_DIALOG_VISIBLE_MS)
            _uiState.update { it.copy(connectPermission = null, isConnectPermissionResolved = false) }
        }
    }
}

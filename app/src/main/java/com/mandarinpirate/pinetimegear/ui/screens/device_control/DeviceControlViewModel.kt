package com.mandarinpirate.pinetimegear.ui.screens.device_control

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mandarinpirate.domain.BleServiceManager
import com.mandarinpirate.domain.repos.BleConnectionController
import com.mandarinpirate.domain.repos.PreferencesStoreRepo
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.Dispatchers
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
    private val bleRepo: BleConnectionController,
    private val bleServiceManager: BleServiceManager,
) : ViewModel() {
    private val _uiState = MutableStateFlow(DeviceControlState())
    val uiState: StateFlow<DeviceControlState> = _uiState.asStateFlow()

    /** One-off navigation events */
    private val _effects = MutableSharedFlow<DeviceControlEffect>()
    val effects: SharedFlow<DeviceControlEffect> = _effects.asSharedFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val device = preferencesStoreRepo.getSavedDevice()
            if (device == null) {
                // nothing to show here: the screen sends the user to scanning
                _effects.emit(DeviceControlEffect.NoSavedWatch)
                return@launch
            }
            _uiState.update {
                it.copy(isLoading = false, watch = WatchUi(name = device.name, macAddress = device.macAddress))
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            bleRepo.connectionState.collectLatest { connectionState ->
                _uiState.update { it.copy(connection = connectionState.toUiConnectionState()) }
                // TODO(ble): when Connected, subscribe to battery level and update `battery`
                //  (was GattBatteryClient.subscribeOnPercentageNotification())
            }
        }
    }

    fun sendEvent(event: DeviceControlEvent) {
        when (event) {
            DeviceControlEvent.TryToConnect -> {
                val watch = uiState.value.watch ?: return
                // the saved device is what the service connects to; only name+MAC are needed
                bleServiceManager.startService(
                    com.mandarinpirate.domain.models.BluetoothDevice(name = watch.name, macAddress = watch.macAddress)
                )
            }

            DeviceControlEvent.TryToDisconnect -> bleServiceManager.stopService()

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
            is DeviceControlEvent.DeleteWatch -> viewModelScope.launch(Dispatchers.IO) {
                bleServiceManager.stopService()
                preferencesStoreRepo.clearSavedDevice()
                // TODO(storage): if event.deleteHistory, delete stored data history (no history storage yet)
                _uiState.update { it.copy(dialog = null, watch = null) }
                _effects.emit(DeviceControlEffect.WatchRemoved)
            }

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
}

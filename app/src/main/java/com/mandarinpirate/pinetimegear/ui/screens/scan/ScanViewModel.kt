package com.mandarinpirate.pinetimegear.ui.screens.scan

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mandarinpirate.domain.ScanStatus
import com.mandarinpirate.domain.models.BleScanFilter
import com.mandarinpirate.domain.models.BondResult
import com.mandarinpirate.domain.repos.BleBonder
import com.mandarinpirate.domain.repos.BleScanDataSource
import com.mandarinpirate.domain.repos.CompanionRepo
import com.mandarinpirate.domain.repos.PreferencesStoreRepo
import com.mandarinpirate.pinetimegear.Const.PINETIME_DEVICE_NAME
import com.mandarinpirate.pinetimegear.Const.PINETIME_UUID_SERVICE
import com.mandarinpirate.pinetimegear.ui.entities.AlertDialogData
import com.mandarinpirate.pinetimegear.ui.entities.AppIssueType
import com.mandarinpirate.pinetimegear.ui.entities.BluetoothDeviceUi
import com.mandarinpirate.pinetimegear.ui.entities.IssuePermissionStatus
import com.mandarinpirate.pinetimegear.ui.getIssueTypeByPermission
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@SuppressLint("MissingPermission")
@HiltViewModel
class ScanViewModel @Inject constructor(
    private val bluetoothManager: BluetoothManager,
    private val bleScannerRepo: BleScanDataSource,
    private val preferencesStoreRepo: PreferencesStoreRepo,
    private val bleBonder: BleBonder,
    private val companionRepo: CompanionRepo
) : ViewModel() {
    private val _uiState = MutableStateFlow(ScanState())

    val uiState: StateFlow<ScanState> = _uiState.stateIn(
        viewModelScope, WhileSubscribed(5_000),
        ScanState()
    )

    private val _sharedStateOpenNextScreen = MutableSharedFlow<Boolean>()
    val sharedStateOpenNextScreen = _sharedStateOpenNextScreen.asSharedFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            uiState
                .map { state -> state.issues }
                .distinctUntilChanged()
                .collect { issues -> if (issues.isNotEmpty()) stopBleScanning() }
        }
    }

    private var bleScannerJob: Job? = null
    private var bondingJob: Job? = null
    private var associationCheckJob: Job? = null

    fun sendEvent(event: ScanEvent) {
        when (event) {
            is ScanEvent.FirstOnResume -> _uiState.update { it.copy(isItFirstOnResume = false) }

            is ScanEvent.ScanButtonPressed -> {
                when (uiState.value.scanButtonState) {
                    ScanButtonState.ISSUE -> Unit // the button is disabled while issues exist

                    ScanButtonState.READY_FOR_SCANNING -> {
                        startBleScanCollect()
                        _uiState.update {
                            it.copy(
                                scanButtonState = ScanButtonState.IS_SCANNING,
                                scannedDevices = emptySet()
                            )
                        }
                    }

                    ScanButtonState.IS_SCANNING -> {
                        stopBleScanCollect()
                        _uiState.update { it.copy(scanButtonState = ScanButtonState.READY_FOR_SCANNING) }
                    }
                }
            }

            is ScanEvent.InitBluetoothAvailability -> {
                val newIssues = uiState.value.issues.toMutableSet()
                if (!event.isBluetoothAvailable) newIssues.add(AppIssueType.HardwareIssue.BluetoothIsNotAvailable)
                if (!event.isBluetoothLEAvailable) newIssues.add(AppIssueType.HardwareIssue.BLEIsNotAvailable)

                _uiState.update {
                    it.copy(
                        issues = newIssues,
                        scanButtonState = getScanButtonState(
                            isIssueListEmpty = newIssues.isEmpty()
                        )
                    )
                }
            }

            ScanEvent.RequireToCheckIsBluetoothEnabled ->
                setBluetoothDisabledIssue(!bluetoothManager.adapter.isEnabled)

            is ScanEvent.TryToEnableBluetooth -> {
                _uiState.update { it.copy(isBluetoothEnabled = event.isSuccessful) }
                setBluetoothDisabledIssue(!event.isSuccessful)
            }

            is ScanEvent.BluetoothStateChanged -> {
                _uiState.update { it.copy(isBluetoothEnabled = event.isEnabled) }
                setBluetoothDisabledIssue(!event.isEnabled)
            }

            is ScanEvent.DismissAlertDialog -> _uiState.update { it.copy(alertDialogData = null) }
            is ScanEvent.OpenIssueDialog -> _uiState.update { it.copy(openedIssueDialog = event.issue) }
            is ScanEvent.DismissIssueDialog -> _uiState.update { it.copy(openedIssueDialog = null) }

            is ScanEvent.OnGrantedPermissions -> {

                val grantedPermissionsInIssueType: Set<AppIssueType> = getIssueTypeByPermission(
                    event.grantedPermission,
                    IssuePermissionStatus.NOT_GRANTED
                )

                val updatedIssues = uiState.value.issues.filterNot { issue ->
                    grantedPermissionsInIssueType.any{ granted ->
                        issue::class == granted::class
                    }
                }.toSet()

                val updatedPairedDevices =
                    if (updatedIssues.isEmpty()) //I've done it this way, so user is not available to select device in case all perm are granted except Notification, bcs foreground service requires notification to be shown
                        // other bonded devices are of no use to the app, and tapping one would
                        // remove its bond, unpairing e.g. the user's headphones
                        bluetoothManager.adapter.bondedDevices.toList()
                            .map {
                                BluetoothDeviceUi(name = it.name.orEmpty(), macAddress = it.address)
                            }
                            .filter { it.isPineTime }
                            .toSet()
                    else _uiState.value.pairedDevices

                _uiState.update {
                    it.copy(
                        alertDialogData = null,
                        issues = updatedIssues,
                        scanButtonState = getScanButtonState(updatedIssues.isEmpty()),
                        pairedDevices = updatedPairedDevices

                    )
                }
            }

            is ScanEvent.OnNotGrantedPermissions -> addIssuesByPermissionsAndStatus(
                event.notGrantedPermission,
                permissionStatus = IssuePermissionStatus.NOT_GRANTED
            )

            is ScanEvent.OnDeniedPermissions -> addIssuesByPermissionsAndStatus(
                event.deniedPermission,
                permissionStatus = IssuePermissionStatus.DENIED,
            )

            ScanEvent.EnablingBluetoothNoPermissionException -> _uiState.update { state ->
                // Android won't turn Bluetooth on without the Bluetooth permission:
                // switch the open dialog to that permission so the user can fix it first
                val bluetoothPermissionIssue =
                    state.issues.firstOrNull { it is AppIssueType.Permissions.Bluetooth }
                state.copy(
                    openedIssueDialog = bluetoothPermissionIssue ?: state.openedIssueDialog,
                    scanButtonState = getScanButtonState(state.issues.isEmpty())
                )
            }

            is ScanEvent.OnScanResult -> {
                val device = BluetoothDeviceUi.fromDomain(event.scannedDevice)
                _uiState.update {
                    // remove + add so a repeated advertisement refreshes the RSSI of a known device
                    it.copy(scannedDevices = it.scannedDevices - device + device)
                }
            }

            is ScanEvent.OnScanFailed -> {
                _uiState.update { state ->
                    state.copy(
                        alertDialogData = event.alertDialogData,
                        scanButtonState = getScanButtonState(state.issues.isEmpty())
                    )
                }
            }

            is ScanEvent.DeviceSelected -> selectDevice(event.device)

            ScanEvent.RetryBonding -> {
                val bonding = _uiState.value.bonding
                if (bonding is BondingUiState.Failed) startBonding(bonding.device)
            }

            ScanEvent.CancelBonding -> {
                bondingJob?.cancel()
                bondingJob = null
                _uiState.update { it.copy(bonding = BondingUiState.Idle) }
            }

            ScanEvent.CompanionContinue, ScanEvent.CompanionRetry -> {
                val device = when (val companion = _uiState.value.companion) {
                    is CompanionUiState.Explaining -> companion.device
                    is CompanionUiState.Denied -> companion.device
                    is CompanionUiState.NotFound -> companion.device
                    CompanionUiState.Idle, is CompanionUiState.Requesting -> return
                }
                _uiState.update { it.copy(companion = CompanionUiState.Requesting(device)) }
            }

            ScanEvent.CompanionAssociated -> {
                val companion = _uiState.value.companion as? CompanionUiState.Requesting ?: return
                _uiState.update { it.copy(companion = CompanionUiState.Idle) }
                startBonding(companion.device)
            }

            // TODO: later offer "continue without association" with limited background work
            ScanEvent.CompanionDenied -> finishRequest { CompanionUiState.Denied(it) }

            ScanEvent.CompanionFailed -> finishRequest { CompanionUiState.NotFound(it) }

            ScanEvent.CompanionCancel -> _uiState.update { it.copy(companion = CompanionUiState.Idle) }
        }
    }

    /** Only the first outcome of a request counts. */
    private fun finishRequest(outcome: (BluetoothDeviceUi) -> CompanionUiState) {
        val companion = _uiState.value.companion as? CompanionUiState.Requesting ?: return
        _uiState.update { it.copy(companion = outcome(companion.device)) }
    }

    private fun selectDevice(device: BluetoothDeviceUi) {
        val state = _uiState.value
        if (state.bonding != BondingUiState.Idle || state.companion != CompanionUiState.Idle) return
        if (associationCheckJob?.isActive == true) return

        if (BluetoothAdapter.checkBluetoothAddress(device.macAddress)) {
            stopBleScanning()
            associationCheckJob = viewModelScope.launch {
                if (companionRepo.isAssociated(device.macAddress)) {
                    startBonding(device)
                } else {
                    // TODO: the bond is removed so that any watch surely goes through the CDM
                    //  association and gets its background privileges. A bonded watch does not
                    //  advertise, so the CDM window can't find it.
                    // only a PineTime: other bonded devices of the user must stay paired
                    if (device.isPineTime && bleBonder.isBonded(device.macAddress)) {
                        _uiState.update { it.copy(bonding = BondingUiState.InProgress(device.macAddress)) }
                        bleBonder.removeBond(device.macAddress)
                        _uiState.update { it.copy(bonding = BondingUiState.Idle) }
                    }
                    _uiState.update { it.copy(companion = CompanionUiState.Explaining(device)) }
                }
            }
        } else {
            _uiState.update { it ->
                it.copy(
                    alertDialogData = AlertDialogData(
                        "Invalid mac addr device", //todo fix hardcode
                        message = "Try again",
                        "ok",
                        btnOnClick = { _uiState.update { it.copy(alertDialogData = null) } })
                )
            }
        }
    }

    private fun startBonding(device: BluetoothDeviceUi) {
        _uiState.update { it.copy(bonding = BondingUiState.InProgress(device.macAddress)) }
        bondingJob = viewModelScope.launch(Dispatchers.IO) {
            when (bleBonder.bond(device.macAddress)) {
                BondResult.Bonded, BondResult.AlreadyBonded -> {
                    companionRepo.startObservingPresence(device.macAddress)
                    preferencesStoreRepo.saveDevice(device.toDomainBluetoothDevice())
                    _uiState.update { it.copy(bonding = BondingUiState.Idle) }
                    _sharedStateOpenNextScreen.emit(true)
                }

                BondResult.Failed -> _uiState.update { it.copy(bonding = BondingUiState.Failed(device)) }
            }
        }
    }

    private fun setBluetoothDisabledIssue(isDisabled: Boolean) {
        _uiState.update { state ->
            if (state.issues.contains(AppIssueType.BluetoothIsNotEnabled) == isDisabled) return@update state

            val issues =
                if (isDisabled) state.issues + AppIssueType.BluetoothIsNotEnabled
                else state.issues - AppIssueType.BluetoothIsNotEnabled
            state.copy(issues = issues, scanButtonState = getScanButtonState(issues.isEmpty()))
        }
    }

    private fun getScanButtonState(
        isIssueListEmpty: Boolean,
    ): ScanButtonState {
        val isBleScanning = bleScannerJob != null
        return when {
            !isIssueListEmpty -> {
                ScanButtonState.ISSUE
            }

            isBleScanning -> ScanButtonState.IS_SCANNING
            else -> ScanButtonState.READY_FOR_SCANNING
        }
    }

    private fun startBleScanCollect() {
        if (bleScannerJob != null) return

        bleScannerJob =
            bleScannerRepo.observeBleScan(
                // Android matches a device if it passes ANY of the filters (OR):
                // the DFU service UUID or the default InfiniTime advertising name
                listOf(
                    BleScanFilter(stringOfServiceUuid = PINETIME_UUID_SERVICE),
                    BleScanFilter(deviceName = PINETIME_DEVICE_NAME),
                )
            )
                .onEach { value ->
                    when (value) {
                        is ScanStatus.DeviceFound -> sendEvent(ScanEvent.OnScanResult(value.device))

                        ScanStatus.BluetoothIsNotEnabled -> addIssue(AppIssueType.BluetoothIsNotEnabled)
                        ScanStatus.BluetoothIsNotAvailable -> addIssue(AppIssueType.HardwareIssue.BluetoothIsNotAvailable)

                        is ScanStatus.PermissionNotProvided -> addIssuesByPermissionsAndStatus(
                            listOf(value.notProvidedPermission),
                            permissionStatus = IssuePermissionStatus.NOT_GRANTED
                        )

                        ScanStatus.ScanFailed.PowerOptimizedScanUnsupported -> addIssue(
                            AppIssueType.BluetoothScanIssue.PowerOptimizedScanUnsupported
                        )

                        ScanStatus.ScanFailed.ApplicationRegistrationFailed -> addIssue(
                            AppIssueType.BluetoothScanIssue.ApplicationRegistrationFailed
                        )

                        ScanStatus.ScanFailed.OutOfHardwareResources -> addIssue(AppIssueType.BluetoothScanIssue.OutOfHardwareResources)
                        ScanStatus.ScanFailed.InternalError -> addIssue(AppIssueType.BluetoothScanIssue.InternalError)
                        ScanStatus.ScanFailed.ThisAppTriesScanToFrequently -> addIssue(
                            AppIssueType.BluetoothScanIssue.ThisAppTriesScanToFrequently
                        )

                        ScanStatus.ScanFailed.ScanWithSameSettingsIsAlreadyStarted -> addIssue(
                            AppIssueType.BluetoothScanIssue.ScanWithSameSettingsIsAlreadyStarted
                        )

                        is ScanStatus.ScanFailed.UndefinedErrorCode -> addIssue(
                            AppIssueType.BluetoothScanIssue.UndefinedError(value.errorCode)
                        )
                    }

                }.launchIn(viewModelScope)
    }

    private fun stopBleScanCollect() {
        bleScannerJob?.cancel()
        bleScannerJob = null
    }

    private fun stopBleScanning() {
        stopBleScanCollect()
        _uiState.update { it.copy(scanButtonState = getScanButtonState(uiState.value.issues.isEmpty())) }
    }

    private fun addIssuesByPermissionsAndStatus(
        notGrantedPermissions: List<String>,
        permissionStatus: IssuePermissionStatus
    ) {
        val newIssues =
            getIssueTypeByPermission(notGrantedPermissions, permissionStatus)

        _uiState.update { state ->

            val updatedIssues = state.issues
                .filterNot { oldIssue ->
                    newIssues.any { newIssue ->
                        oldIssue::class == newIssue::class
                    }
                }
                .toSet()
                .plus(newIssues)

            state.copy(
                issues = updatedIssues,
                scanButtonState = getScanButtonState(updatedIssues.isEmpty())
            )
        }
    }

    private fun addIssue(issueType: AppIssueType) {
        val issue: Set<AppIssueType> =
            _uiState.value.issues.plus(issueType)
        _uiState.update {
            it.copy(
                issues = issue,
                scanButtonState = getScanButtonState(issue.isEmpty())
            )
        }
    }

    override fun onCleared() {
        stopBleScanCollect()
    }
}
package com.mandarinpirate.pinetimegear.ui.screens.scan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import com.mandarinpirate.pinetimegear.R
import com.mandarinpirate.pinetimegear.ui.entities.BluetoothDeviceUi
import com.mandarinpirate.pinetimegear.ui.screens.scan.components.BleDeviceCard

@Composable
fun PairedDevicesContent(
    pairedDevices: Set<BluetoothDeviceUi>,
    bonding: BondingUiState,
    cardsEnabled: Boolean,
    selectDevice: (BluetoothDeviceUi) -> Unit
) {
    if (pairedDevices.isNotEmpty()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(dimensionResource(R.dimen.scan_screen_horizontal_padding)),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.ble_devices_list_space_between_items)),
        ) {
            items(
                items = pairedDevices.toList(),
                key = { it.macAddress }
            ) { pairedDevice ->
                BleDeviceCard(
                    modifier = Modifier.animateItem(),
                    device = pairedDevice,
                    showSignal = false,
                    isBonding = bonding == BondingUiState.InProgress(pairedDevice.macAddress),
                    enabled = cardsEnabled,
                    onClick = { selectDevice(pairedDevice) }
                )
            }
        }
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = stringResource(R.string.text_no_paired_devices))
        }
    }
}

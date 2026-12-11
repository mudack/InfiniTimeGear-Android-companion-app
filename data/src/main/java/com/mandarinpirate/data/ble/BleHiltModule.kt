package com.mandarinpirate.data.ble

import android.bluetooth.BluetoothManager
import android.content.Context
import com.mandarinpirate.data.ble.battery.BatteryClient
import com.mandarinpirate.data.ble.battery.WatchBatteryRepoImpl
import com.mandarinpirate.data.ble.bond.BleBonderImpl
import com.mandarinpirate.data.ble.companion.CompanionRepoImpl
import com.mandarinpirate.data.ble.connection.BleConnectorAdapter
import com.mandarinpirate.data.ble.gatt.GattPort
import com.mandarinpirate.data.ble.gatt.PineTimeBleManager
import com.mandarinpirate.data.ble.gatt.SubscriptionRegistry
import com.mandarinpirate.data.ble.scan.BleScanDataSourceImpl
import com.mandarinpirate.data.ble.scan.SafeBleScannerImpl
import com.mandarinpirate.domain.repos.BleBonder
import com.mandarinpirate.domain.repos.BleConnector
import com.mandarinpirate.domain.repos.BleScanDataSource
import com.mandarinpirate.domain.repos.CompanionRepo
import com.mandarinpirate.domain.repos.WatchBatteryRepo
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object BleHiltModule {

    @Provides
    @Singleton
    fun provideBluetoothManager(
        @ApplicationContext context: Context
    ): BluetoothManager = (context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager)

    @Provides
    @Singleton
    fun provideBleScanDataSource(
        @ApplicationContext context: Context,
        bluetoothManager: BluetoothManager
    ): BleScanDataSource = BleScanDataSourceImpl(
        SafeBleScannerImpl(
            bluetoothManager = bluetoothManager,
            context = context
        )
    )

    @Provides
    @Singleton
    fun providePineTimeBleManager(
        @ApplicationContext context: Context
    ): PineTimeBleManager = PineTimeBleManager(context, SubscriptionRegistry())

    @Provides
    @Singleton
    fun provideGattPort(manager: PineTimeBleManager): GattPort = manager

    @Provides
    @Singleton
    fun provideBleConnector(
        @ApplicationContext context: Context,
        bluetoothManager: BluetoothManager,
        manager: PineTimeBleManager
    ): BleConnector = BleConnectorAdapter(context, bluetoothManager, manager)

    @Provides
    @Singleton
    fun provideBleBonder(
        @ApplicationContext context: Context,
        bluetoothManager: BluetoothManager
    ): BleBonder = BleBonderImpl(context, bluetoothManager)

    @Provides
    @Singleton
    fun provideCompanionRepo(
        @ApplicationContext context: Context
    ): CompanionRepo = CompanionRepoImpl(context)

    @Provides
    @Singleton
    fun provideBatteryClient(gattPort: GattPort): BatteryClient = BatteryClient(gattPort)

    @Provides
    @Singleton
    fun provideWatchBatteryRepo(
        connector: BleConnector,
        client: BatteryClient
    ): WatchBatteryRepo = WatchBatteryRepoImpl(connector, client)
}

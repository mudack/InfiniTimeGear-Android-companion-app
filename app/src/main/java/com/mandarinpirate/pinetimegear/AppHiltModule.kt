package com.mandarinpirate.pinetimegear

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.mandarinpirate.data.data_store.PreferencesStoreRepoImpl
import com.mandarinpirate.data.string_provider.StringProvider
import com.mandarinpirate.data.string_provider.StringProviderImpl
import com.mandarinpirate.domain.BleServiceManager
import com.mandarinpirate.domain.repos.BleConnector
import com.mandarinpirate.domain.repos.PreferencesStoreRepo
import com.mandarinpirate.pinetimegear.service.BlePermissionNotifier
import com.mandarinpirate.pinetimegear.service.BleServiceManagerImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppHiltModule {

    @Provides
    @Singleton
    fun provideStringProvider(
        @ApplicationContext context: Context
    ): StringProvider = StringProviderImpl(context)

    @Provides
    @Singleton
    fun provideBleServiceManager(
        @ApplicationContext context: Context,
        preferencesStoreRepo: PreferencesStoreRepo,
        bleConnector: BleConnector,
        permissionNotifier: BlePermissionNotifier
    ): BleServiceManager =
        BleServiceManagerImpl(context, preferencesStoreRepo, bleConnector, permissionNotifier)

    @Provides
    @Singleton
    fun provideBlePermissionNotifier(
        @ApplicationContext context: Context
    ): BlePermissionNotifier = BlePermissionNotifier(context)

    @Provides
    @Singleton
    fun providePreferencesDataStore(
        @ApplicationContext context: Context
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = null,
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    ) { context.preferencesDataStoreFile(Const.PREFERENCES_DATA_STORE_FILE_NAME) }

    @Provides
    @Singleton
    fun providePreferencesStoreRepo(
        dataStore: DataStore<Preferences>
    ): PreferencesStoreRepo = PreferencesStoreRepoImpl(dataStore)
}

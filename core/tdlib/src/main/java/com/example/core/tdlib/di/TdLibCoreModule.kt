package com.example.core.tdlib.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.tdlib.config.TdLibStorageLayout
import com.example.core.tdlib.database.RoomTelegramModeSecureStore
import com.example.core.tdlib.database.TelegramModeDatabase
import com.example.core.tdlib.database.TelegramModeSecureStore
import com.example.core.tdlib.database.dao.TdChatDraftDao
import com.example.core.tdlib.database.dao.TdFileTransferDao
import com.example.core.tdlib.database.dao.TdSessionDao
import com.example.core.tdlib.database.dao.TdSyncCursorDao
import com.example.core.tdlib.jni.AndroidTdLibNativeBridge
import com.example.core.tdlib.jni.TdLibNativeBridge
import com.example.core.tdlib.security.AndroidKeystoreTdLibCipher
import com.example.core.tdlib.security.TdLibCipher
import com.example.core.tdlib.security.TdLibDatabaseKeyManager
import com.example.core.tdlib.security.TdLibKeyStore
import com.example.core.tdlib.wrapper.NativeTdLibClientTransportFactory
import com.example.core.tdlib.wrapper.TdLibClientTransportFactory
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class TdLibKeysDataStore

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class TdLibIoScope

private val Context.tdLibKeysDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "telegram_mode_tdlib_keys"
)

@Module
@InstallIn(SingletonComponent::class)
object TdLibCoreModule {

    @Provides
    @Singleton
    @TdLibKeysDataStore
    fun provideTdLibKeysDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.tdLibKeysDataStore

    @Provides
    @Singleton
    @TdLibIoScope
    fun provideTdLibIoScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Provides
    @Singleton
    fun provideTdLibStorageLayout(@ApplicationContext context: Context): TdLibStorageLayout =
        TdLibStorageLayout(context.filesDir)

    @Provides
    @Singleton
    fun provideTelegramModeDatabase(@ApplicationContext context: Context): TelegramModeDatabase =
        TelegramModeDatabase.build(context)

    @Provides
    fun provideTdSessionDao(database: TelegramModeDatabase): TdSessionDao =
        database.sessionDao()

    @Provides
    fun provideTdSyncCursorDao(database: TelegramModeDatabase): TdSyncCursorDao =
        database.syncCursorDao()

    @Provides
    fun provideTdChatDraftDao(database: TelegramModeDatabase): TdChatDraftDao =
        database.chatDraftDao()

    @Provides
    fun provideTdFileTransferDao(database: TelegramModeDatabase): TdFileTransferDao =
        database.fileTransferDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class TdLibCoreBindingsModule {

    @Binds
    @Singleton
    abstract fun bindTdLibNativeBridge(impl: AndroidTdLibNativeBridge): TdLibNativeBridge

    @Binds
    @Singleton
    abstract fun bindTdLibCipher(impl: AndroidKeystoreTdLibCipher): TdLibCipher

    @Binds
    @Singleton
    abstract fun bindTdLibKeyStore(impl: TdLibDatabaseKeyManager): TdLibKeyStore

    @Binds
    @Singleton
    abstract fun bindTdLibClientTransportFactory(
        impl: NativeTdLibClientTransportFactory
    ): TdLibClientTransportFactory

    @Binds
    @Singleton
    abstract fun bindTelegramModeSecureStore(
        impl: RoomTelegramModeSecureStore
    ): TelegramModeSecureStore
}

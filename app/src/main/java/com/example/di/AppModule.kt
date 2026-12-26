package com.example.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import androidx.work.WorkManager
import com.example.BuildConfig
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.example.core.data.local.BlackMessengerDatabase
import com.example.core.data.local.BmCustomDao
import com.example.core.data.local.BmVideoDao
import com.example.core.data.local.RoomTelegramLocalCacheStore
import com.example.core.data.local.TelegramLocalCacheStore
import com.example.core.data.local.TgCacheDao
import com.example.core.data.local.UploadDao
import com.example.core.security.MultiAccountStore
import com.example.core.security.SecureTokenStore
import com.example.core.security.TdLibEncryptionKeyProvider
import com.example.tdlib.AndroidTdLibEnvironmentProvider
import com.example.tdlib.AndroidTelegramMediaStaging
import com.example.tdlib.TdLibClientGateway
import com.example.tdlib.TdLibClientGatewayImpl
import com.example.tdlib.TdLibEnvironmentProvider
import com.example.tdlib.TdLibSessionDriverFactory
import com.example.tdlib.TdlCoroutinesDriverFactory
import com.example.tdlib.TelegramMediaStaging
import com.example.tdlib.TelegramTdLibStreamBridge
import com.example.videoplayer.TdLibStreamBridge
import com.example.update.checker.AppBuildInfoProvider
import com.example.update.checker.DataStoreUpdateCacheStore
import com.example.update.checker.DefaultAppBuildInfoProvider
import com.example.update.checker.OkHttpVersionManifestFetcher
import com.example.update.checker.UpdateCacheStore
import com.example.update.checker.VersionManifestFetcher
import com.example.update.downloader.AndroidApkUpdateStorage
import com.example.update.downloader.ApkBinaryFetcher
import com.example.update.downloader.ApkUpdateStorage
import com.example.update.downloader.OkHttpApkBinaryFetcher
import com.example.update.installer.AndroidPackageArchiveVerifier
import com.example.update.installer.AndroidPackageInstallerSessionDriver
import com.example.update.installer.PackageArchiveVerifier
import com.example.update.installer.PackageInstallerSessionDriver
import com.example.voip.NtgCallsVoipEngine
import com.example.voip.TelegramVoipEngine
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

private val Context.blackDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "black_messenger_secure_prefs"
)

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.blackDataStore

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): BlackMessengerDatabase =
        Room.databaseBuilder(
            context,
            BlackMessengerDatabase::class.java,
            "black_messenger.db"
        )
            .addMigrations(
                BlackMessengerDatabase.MIGRATION_1_2,
                BlackMessengerDatabase.MIGRATION_2_3,
                BlackMessengerDatabase.MIGRATION_3_4,
                BlackMessengerDatabase.MIGRATION_4_5
            )
            .build()

    @Provides
    fun provideUploadDao(db: BlackMessengerDatabase): UploadDao = db.uploadDao()

    @Provides
    fun provideTgCacheDao(db: BlackMessengerDatabase): TgCacheDao = db.tgCacheDao()

    @Provides
    fun provideBmCustomDao(db: BlackMessengerDatabase): BmCustomDao = db.bmCustomDao()

    @Provides
    fun provideBmVideoDao(db: BlackMessengerDatabase): BmVideoDao = db.bmVideoDao()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
            else HttpLoggingInterceptor.Level.NONE
            redactHeader("Authorization")
            redactHeader("Cookie")
            redactHeader("Set-Cookie")
        }
        return OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    @Provides
    @Singleton
    fun provideWorkManager(@ApplicationContext context: Context): WorkManager =
        WorkManager.getInstance(context)

    @Provides
    @Singleton
    fun provideFirebaseFirestore(@ApplicationContext context: Context): FirebaseFirestore =
        FirebaseFirestore.getInstance(
            FirebaseApp.getInstance(),
            context.getString(R.string.firestore_database_id)
        )
}

@Module
@InstallIn(SingletonComponent::class)
abstract class GatewayBindingsModule {
    @Binds
    @Singleton
    abstract fun bindTdLibGateway(impl: TdLibClientGatewayImpl): TdLibClientGateway

    @Binds
    @Singleton
    abstract fun bindTdLibEnvironment(impl: AndroidTdLibEnvironmentProvider): TdLibEnvironmentProvider

    @Binds
    @Singleton
    abstract fun bindTdLibDriverFactory(impl: TdlCoroutinesDriverFactory): TdLibSessionDriverFactory

    @Binds
    @Singleton
    abstract fun bindTelegramMediaStaging(impl: AndroidTelegramMediaStaging): TelegramMediaStaging

    @Binds
    @Singleton
    abstract fun bindTdLibEncryptionKeyProvider(impl: SecureTokenStore): TdLibEncryptionKeyProvider

    @Binds
    @Singleton
    abstract fun bindMultiAccountStore(impl: SecureTokenStore): MultiAccountStore

    @Binds
    @Singleton
    abstract fun bindTelegramLocalCacheStore(impl: RoomTelegramLocalCacheStore): TelegramLocalCacheStore

    @Binds
    @Singleton
    abstract fun bindAppBuildInfoProvider(impl: DefaultAppBuildInfoProvider): AppBuildInfoProvider

    @Binds
    @Singleton
    abstract fun bindVersionManifestFetcher(impl: OkHttpVersionManifestFetcher): VersionManifestFetcher

    @Binds
    @Singleton
    abstract fun bindUpdateCacheStore(impl: DataStoreUpdateCacheStore): UpdateCacheStore

    @Binds
    @Singleton
    abstract fun bindApkBinaryFetcher(impl: OkHttpApkBinaryFetcher): ApkBinaryFetcher

    @Binds
    @Singleton
    abstract fun bindApkUpdateStorage(impl: AndroidApkUpdateStorage): ApkUpdateStorage

    @Binds
    @Singleton
    abstract fun bindPackageArchiveVerifier(impl: AndroidPackageArchiveVerifier): PackageArchiveVerifier

    @Binds
    @Singleton
    abstract fun bindPackageInstallerDriver(impl: AndroidPackageInstallerSessionDriver): PackageInstallerSessionDriver

    @Binds
    @Singleton
    abstract fun bindTelegramVoipEngine(impl: NtgCallsVoipEngine): TelegramVoipEngine

    @Binds
    @Singleton
    abstract fun bindTdLibStreamBridge(impl: TelegramTdLibStreamBridge): TdLibStreamBridge
}

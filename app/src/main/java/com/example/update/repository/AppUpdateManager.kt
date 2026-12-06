package com.example.update.repository

import android.content.Intent
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.update.checker.AppBuildInfoProvider
import com.example.update.checker.UpdateCacheStore
import com.example.update.checker.VersionChecker
import com.example.update.downloader.ApkDownloader
import com.example.update.installer.ApkInstaller
import com.example.update.model.ApkDownloadState
import com.example.update.model.ApkInstallState
import com.example.update.model.AppUpdateUiState
import com.example.update.model.UpdateAvailability
import com.example.update.worker.UpdateCheckWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppUpdateManager @Inject constructor(
    private val versionChecker: VersionChecker,
    private val cacheStore: UpdateCacheStore,
    private val apkDownloader: ApkDownloader,
    private val apkInstaller: ApkInstaller,
    private val buildInfo: AppBuildInfoProvider,
    private val workManager: WorkManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val checkMutex = Mutex()
    private val _availability = MutableStateFlow<UpdateAvailability>(UpdateAvailability.Idle)
    private val _canRequestInstalls = MutableStateFlow(apkInstaller.canRequestPackageInstalls())

    @Volatile
    private var startupCheckRan = false

    val consentLaunchEvents: SharedFlow<Intent> = apkInstaller.consentLaunchEvents

    val uiState: StateFlow<AppUpdateUiState> = combine(
        cacheStore.repoConfigFlow,
        cacheStore.cacheRecordFlow,
        _availability,
        apkDownloader.state,
        apkInstaller.installState,
        _canRequestInstalls
    ) { values ->
        val repoConfig = values[0] as com.example.update.model.UpdateRepoConfig
        val cacheRecord = values[1] as com.example.update.model.CachedUpdateRecord
        val availability = values[2] as UpdateAvailability
        val downloadState = values[3] as ApkDownloadState
        val installState = values[4] as ApkInstallState
        val canInstall = values[5] as Boolean

        val checkedTs = when (availability) {
            is UpdateAvailability.UpToDate -> availability.checkedAtEpochMs
            is UpdateAvailability.UpdateAvailable -> availability.checkedAtEpochMs
            is UpdateAvailability.Error -> availability.checkedAtEpochMs
            else -> cacheRecord.lastCheckedEpochMs
        }

        AppUpdateUiState(
            installedVersionCode = buildInfo.installedVersionCode,
            installedVersionName = buildInfo.installedVersionName,
            applicationId = buildInfo.applicationId,
            repoConfig = repoConfig,
            availability = availability,
            downloadState = downloadState,
            installState = installState,
            lastCheckedEpochMs = checkedTs,
            dismissedVersionCode = cacheRecord.dismissedVersionCode,
            canRequestPackageInstalls = canInstall
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = AppUpdateUiState(
            installedVersionCode = buildInfo.installedVersionCode,
            installedVersionName = buildInfo.installedVersionName,
            applicationId = buildInfo.applicationId,
            canRequestPackageInstalls = apkInstaller.canRequestPackageInstalls()
        )
    )

    init {
        scope.launch {
            val cached = versionChecker.getCachedAvailability()
            if (cached !is UpdateAvailability.Idle) {
                _availability.value = cached
            }
        }
    }

    fun schedulePeriodicBackgroundChecks() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(12, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniquePeriodicWork(
            UpdateCheckWorker.UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun checkOnStartup() {
        if (startupCheckRan) return
        startupCheckRan = true
        schedulePeriodicBackgroundChecks()
        scope.launch {
            checkForUpdates(forceRefresh = false)
        }
    }

    fun checkForUpdatesManual() {
        scope.launch {
            checkForUpdates(forceRefresh = true)
        }
    }

    suspend fun checkForUpdates(forceRefresh: Boolean): UpdateAvailability = checkMutex.withLock {
        _canRequestInstalls.value = apkInstaller.canRequestPackageInstalls()
        _availability.value = UpdateAvailability.Checking
        val result = versionChecker.checkForUpdates(forceRefresh = forceRefresh)
        _availability.value = result
        result
    }

    fun startOrRetryDownload() {
        val available = _availability.value as? UpdateAvailability.UpdateAvailable ?: return
        val repoConfig = uiState.value.repoConfig
        scope.launch {
            apkInstaller.resetState()
            apkDownloader.downloadVerifiedApk(available.manifest, repoConfig)
        }
    }

    fun installDownloadedApk() {
        refreshInstallPermission()
        val ready = apkDownloader.state.value as? ApkDownloadState.ReadyToInstall ?: return
        scope.launch {
            apkInstaller.installVerifiedApk(
                apkFilePath = ready.apkFilePath,
                manifest = ready.manifest,
                expectedPackageName = buildInfo.applicationId
            )
        }
    }

    fun refreshInstallPermission() {
        val granted = apkInstaller.canRequestPackageInstalls()
        _canRequestInstalls.value = granted
        if (granted && apkInstaller.installState.value is ApkInstallState.NeedsInstallPermission) {
            apkInstaller.resetState()
        }
    }

    fun onConsentLaunchFailed(reason: String) {
        apkInstaller.markConsentLaunchFailed(reason)
    }

    fun createUnknownSourcesSettingsIntent(): Intent = apkInstaller.createManageUnknownSourcesIntent()

    fun dismissUpdateForVersion(versionCode: Int) {
        scope.launch {
            cacheStore.setDismissedVersionCode(versionCode)
        }
    }

    fun updateRepositoryConfig(
        owner: String,
        repo: String,
        branch: String = com.example.update.model.UpdateRepoConfig.DEFAULT_BRANCH
    ) {
        scope.launch {
            cacheStore.setRepoConfig(owner, repo, branch)
            apkDownloader.reset()
            apkInstaller.resetState()
            if (owner.isNotBlank()) {
                checkForUpdates(forceRefresh = true)
            } else {
                _availability.value = UpdateAvailability.Idle
            }
        }
    }
}

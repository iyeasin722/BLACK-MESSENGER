package com.example.ui.update

import android.content.Intent
import androidx.lifecycle.ViewModel
import com.example.update.model.AppUpdateUiState
import com.example.update.repository.AppUpdateManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    private val updateManager: AppUpdateManager
) : ViewModel() {

    val uiState: StateFlow<AppUpdateUiState> = updateManager.uiState
    val consentLaunchEvents: SharedFlow<Intent> = updateManager.consentLaunchEvents

    fun checkOnStartup() = updateManager.checkOnStartup()

    fun checkForUpdatesManual() = updateManager.checkForUpdatesManual()

    fun startOrRetryDownload() = updateManager.startOrRetryDownload()

    fun installDownloadedApk() = updateManager.installDownloadedApk()

    fun refreshInstallPermission() = updateManager.refreshInstallPermission()

    fun onConsentLaunchFailed(reason: String) = updateManager.onConsentLaunchFailed(reason)

    fun createUnknownSourcesSettingsIntent(): Intent = updateManager.createUnknownSourcesSettingsIntent()

    fun dismissUpdateForVersion(versionCode: Int) = updateManager.dismissUpdateForVersion(versionCode)

    fun updateRepositoryConfig(
        owner: String,
        repo: String,
        branch: String = com.example.update.model.UpdateRepoConfig.DEFAULT_BRANCH
    ) = updateManager.updateRepositoryConfig(owner, repo, branch)
}

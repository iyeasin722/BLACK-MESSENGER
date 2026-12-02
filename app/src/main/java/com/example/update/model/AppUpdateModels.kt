package com.example.update.model

import kotlinx.serialization.Serializable
import java.util.Locale

@Serializable
data class RemoteVersionManifest(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String = "",
    val sha256: String = "",
    val mandatory: Boolean = false,
    val minSupportedVersion: Int = 1,
    val changelog: List<String> = emptyList(),
    val fileSizeBytes: Long? = null,
    val releaseTag: String? = null
)

@Serializable
data class GitHubReleaseDto(
    val tag_name: String = "",
    val name: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubReleaseAssetDto> = emptyList()
)

@Serializable
data class GitHubReleaseAssetDto(
    val name: String = "",
    val browser_download_url: String = "",
    val size: Long = 0L,
    val content_type: String = ""
)

data class UpdateRepoConfig(
    val owner: String = DEFAULT_OWNER,
    val repo: String = DEFAULT_REPO_NAME,
    val branch: String = DEFAULT_BRANCH
) {
    val normalizedOwner: String
        get() = owner.trim()

    val normalizedRepo: String
        get() = repo.trim().ifBlank { DEFAULT_REPO_NAME }

    val normalizedBranch: String
        get() = branch.trim().ifBlank { DEFAULT_BRANCH }

    val isConfigured: Boolean
        get() = normalizedOwner.isNotBlank() &&
            !normalizedOwner.equals("REPLACE_WITH_GITHUB_OWNER", ignoreCase = true) &&
            normalizedRepo.isNotBlank()

    val repositoryWebUrl: String
        get() = if (isConfigured) {
            "https://github.com/$normalizedOwner/$normalizedRepo"
        } else {
            "https://github.com/$DEFAULT_OWNER/$DEFAULT_REPO_NAME"
        }

    val versionJsonRawUrl: String
        get() = "https://raw.githubusercontent.com/$normalizedOwner/$normalizedRepo/$normalizedBranch/version.json"

    val latestReleaseApiUrl: String
        get() = "https://api.github.com/repos/$normalizedOwner/$normalizedRepo/releases/latest"

    fun targetReleaseApkUrl(
        tag: String = EXPECTED_RELEASE_TAG,
        apkFilename: String = "BLACK-MESSENGER-$tag.apk"
    ): String = "https://github.com/$normalizedOwner/$normalizedRepo/releases/download/$tag/$apkFilename"

    companion object {
        const val DEFAULT_OWNER = "iyeasin722"
        const val DEFAULT_REPO_NAME = "BLACK-MESSENGER"
        const val DEFAULT_BRANCH = "main"
        const val EXPECTED_RELEASE_TAG = "v1.0.1"
        const val EXPECTED_APK_FILENAME = "BLACK-MESSENGER-v1.0.1.apk"
    }
}

enum class UpdateErrorKind {
    OFFLINE,
    RATE_LIMITED,
    MISSING_ASSET,
    INVALID_MANIFEST,
    INVALID_URL,
    REPO_NOT_CONFIGURED,
    NETWORK_FAILURE
}

sealed interface UpdateAvailability {
    data object Idle : UpdateAvailability
    data object Checking : UpdateAvailability

    data class UpToDate(
        val installedVersionCode: Int,
        val installedVersionName: String,
        val checkedAtEpochMs: Long
    ) : UpdateAvailability

    data class UpdateAvailable(
        val manifest: RemoteVersionManifest,
        val installedVersionCode: Int,
        val installedVersionName: String,
        val isMandatoryBlocked: Boolean,
        val checkedAtEpochMs: Long,
        val fromCache: Boolean = false
    ) : UpdateAvailability

    data class Error(
        val message: String,
        val kind: UpdateErrorKind,
        val installedVersionCode: Int,
        val installedVersionName: String,
        val checkedAtEpochMs: Long
    ) : UpdateAvailability
}

enum class DownloadErrorKind {
    INVALID_URL,
    DUPLICATE_IN_PROGRESS,
    NETWORK_INTERRUPTED,
    CHECKSUM_MISMATCH,
    STORAGE_FAILURE
}

sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState

    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long?,
        val progressPercent: Int
    ) : ApkDownloadState

    data class VerifyingChecksum(
        val totalBytes: Long
    ) : ApkDownloadState

    data class ReadyToInstall(
        val apkFilePath: String,
        val fileSizeBytes: Long,
        val sha256: String,
        val manifest: RemoteVersionManifest
    ) : ApkDownloadState

    data class Failed(
        val reason: String,
        val kind: DownloadErrorKind
    ) : ApkDownloadState
}

enum class InstallErrorKind {
    UNKNOWN_SOURCES_PERMISSION_DENIED,
    SIGNATURE_MISMATCH,
    INCOMPATIBLE_APK,
    PARSE_ERROR,
    INSUFFICIENT_STORAGE,
    GENERIC_FAILURE
}

sealed interface ApkInstallState {
    data object Idle : ApkInstallState
    data object NeedsInstallPermission : ApkInstallState
    data object LaunchingInstaller : ApkInstallState
    data class AwaitingUserConsent(val versionName: String) : ApkInstallState
    data class Installed(val versionName: String) : ApkInstallState
    data class Cancelled(val message: String) : ApkInstallState
    data class Failed(
        val reason: String,
        val kind: InstallErrorKind
    ) : ApkInstallState
}

data class CachedUpdateRecord(
    val manifestJson: String? = null,
    val etag: String? = null,
    val lastCheckedEpochMs: Long = 0L,
    val lastRepoSlug: String? = null,
    val dismissedVersionCode: Int = 0,
    val notifiedVersionCode: Int = 0
)

data class AppUpdateUiState(
    val installedVersionCode: Int = 1,
    val installedVersionName: String = "1.0",
    val applicationId: String = "com.aistudio.blackmessenger.yxz94k",
    val repoConfig: UpdateRepoConfig = UpdateRepoConfig(),
    val availability: UpdateAvailability = UpdateAvailability.Idle,
    val downloadState: ApkDownloadState = ApkDownloadState.Idle,
    val installState: ApkInstallState = ApkInstallState.Idle,
    val lastCheckedEpochMs: Long = 0L,
    val dismissedVersionCode: Int = 0,
    val canRequestPackageInstalls: Boolean = false
) {
    val activeUpdate: UpdateAvailability.UpdateAvailable?
        get() = availability as? UpdateAvailability.UpdateAvailable

    val isMandatoryFeatureGuardActive: Boolean
        get() = activeUpdate?.isMandatoryBlocked == true

    val shouldShowStartupPrompt: Boolean
        get() {
            val avail = activeUpdate ?: return false
            return avail.isMandatoryBlocked || dismissedVersionCode != avail.manifest.versionCode
        }
}

fun formatApkFileSize(bytes: Long?): String {
    if (bytes == null || bytes <= 0L) return "Size unavailable"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format(Locale.US, "%.2f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
        else -> "$bytes B"
    }
}

package com.example.update.installer

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.example.BuildConfig
import com.example.update.model.ApkInstallState
import com.example.update.model.InstallErrorKind
import com.example.update.model.RemoteVersionManifest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ArchivePrecheckResult {
    data class Valid(
        val packageName: String,
        val versionCode: Long,
        val versionName: String,
        val certSha256Hex: Set<String>
    ) : ArchivePrecheckResult

    data class Failure(
        val kind: InstallErrorKind,
        val reason: String
    ) : ArchivePrecheckResult
}

interface PackageArchiveVerifier {
    fun canRequestPackageInstalls(): Boolean
    fun getInstalledVersionCode(): Long
    fun verifyArchiveCompatibility(
        apkFile: File,
        expectedPackageName: String,
        installedVersionCode: Long
    ): ArchivePrecheckResult
}

interface PackageInstallerSessionDriver {
    fun createManageUnknownSourcesIntent(): Intent
    fun launchConsentFallback(confirmIntent: Intent)
    suspend fun commitApkSession(
        apkFile: File,
        expectedVersionCode: Int,
        expectedVersionName: String
    )
}

@Singleton
class AndroidPackageArchiveVerifier @Inject constructor(
    @ApplicationContext private val context: Context
) : PackageArchiveVerifier {

    override fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    override fun getInstalledVersionCode(): Long {
        val info = getPackageInfoCompat(context.packageName, 0) ?: return BuildConfig.VERSION_CODE.toLong()
        return versionCodeCompat(info)
    }

    override fun verifyArchiveCompatibility(
        apkFile: File,
        expectedPackageName: String,
        installedVersionCode: Long
    ): ArchivePrecheckResult {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return ArchivePrecheckResult.Failure(
                kind = InstallErrorKind.PARSE_ERROR,
                reason = "Downloaded APK file is missing or empty."
            )
        }

        val flags = signingFlagsCompat()
        val archiveInfo = getArchivePackageInfoCompat(apkFile.absolutePath, flags)
            ?: return ArchivePrecheckResult.Failure(
                kind = InstallErrorKind.INCOMPATIBLE_APK,
                reason = "The downloaded file is not a valid Android APK package."
            )

        val pkgName = archiveInfo.packageName.orEmpty()
        if (pkgName != expectedPackageName) {
            return ArchivePrecheckResult.Failure(
                kind = InstallErrorKind.INCOMPATIBLE_APK,
                reason = "APK package ID ($pkgName) does not match $expectedPackageName."
            )
        }

        val archiveVersionCode = versionCodeCompat(archiveInfo)
        if (archiveVersionCode <= installedVersionCode) {
            return ArchivePrecheckResult.Failure(
                kind = InstallErrorKind.INCOMPATIBLE_APK,
                reason = "APK versionCode ($archiveVersionCode) is not higher than installed version ($installedVersionCode)."
            )
        }

        val installedCerts = getPackageInfoCompat(expectedPackageName, flags)
            ?.let(::extractCertDigests)
            .orEmpty()
        val archiveCerts = extractCertDigests(archiveInfo)

        if (archiveCerts.isEmpty()) {
            return ArchivePrecheckResult.Failure(
                kind = InstallErrorKind.SIGNATURE_MISMATCH,
                reason = "Downloaded APK contains no valid signing certificate."
            )
        }

        if (installedCerts.isNotEmpty() && archiveCerts.intersect(installedCerts).isEmpty()) {
            return ArchivePrecheckResult.Failure(
                kind = InstallErrorKind.SIGNATURE_MISMATCH,
                reason = "APK signature mismatch: the update was not signed with the same certificate as the installed BLACK MESSENGER app."
            )
        }

        return ArchivePrecheckResult.Valid(
            packageName = pkgName,
            versionCode = archiveVersionCode,
            versionName = archiveInfo.versionName ?: "",
            certSha256Hex = archiveCerts
        )
    }

    @Suppress("DEPRECATION")
    private fun signingFlagsCompat(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
    }

    @Suppress("DEPRECATION")
    private fun getPackageInfoCompat(packageName: String, flags: Int): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                context.packageManager.getPackageInfo(packageName, flags)
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun getArchivePackageInfoCompat(archivePath: String, flags: Int): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    archivePath,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                context.packageManager.getPackageArchiveInfo(archivePath, flags)
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun versionCodeCompat(info: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }
    }

    @Suppress("DEPRECATION")
    private fun extractCertDigests(info: PackageInfo): Set<String> {
        val rawSignatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            when {
                signingInfo == null -> emptyArray()
                signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners
                else -> signingInfo.signingCertificateHistory
            }
        } else {
            info.signatures
        } ?: return emptySet()

        return rawSignatures.mapNotNull { sig ->
            runCatching {
                val digest = MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
                digest.joinToString("") { "%02x".format(it) }
            }.getOrNull()
        }.toSet()
    }
}

@Singleton
class AndroidPackageInstallerSessionDriver @Inject constructor(
    @ApplicationContext private val context: Context
) : PackageInstallerSessionDriver {

    override fun createManageUnknownSourcesIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    override fun launchConsentFallback(confirmIntent: Intent) {
        confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(confirmIntent) }
    }

    override suspend fun commitApkSession(
        apkFile: File,
        expectedVersionCode: Int,
        expectedVersionName: String
    ) = withContext(Dispatchers.IO) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apkFile.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
            }
        }

        val sessionId = installer.createSession(params)
        val session = installer.openSession(sessionId)
        try {
            session.openWrite("black_messenger_update.apk", 0, apkFile.length()).use { out ->
                apkFile.inputStream().buffered().use { input ->
                    input.copyTo(out)
                }
                session.fsync(out)
            }

            val callbackIntent = Intent(context, UpdateInstallReceiver::class.java).apply {
                action = UpdateInstallReceiver.ACTION_INSTALL_STATUS
                putExtra(UpdateInstallReceiver.EXTRA_EXPECTED_VERSION_CODE, expectedVersionCode)
                putExtra(UpdateInstallReceiver.EXTRA_EXPECTED_VERSION_NAME, expectedVersionName)
            }

            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0

            val statusIntent = PendingIntent.getBroadcast(
                context,
                sessionId,
                callbackIntent,
                flags
            )
            session.commit(statusIntent.intentSender)
        } catch (t: Throwable) {
            runCatching { session.abandon() }
            throw t
        } finally {
            session.close()
        }
    }
}

@Singleton
class ApkInstaller @Inject constructor(
    private val verifier: PackageArchiveVerifier,
    private val sessionDriver: PackageInstallerSessionDriver
) {
    private val _installState = MutableStateFlow<ApkInstallState>(ApkInstallState.Idle)
    val installState: StateFlow<ApkInstallState> = _installState.asStateFlow()

    private val _consentLaunchEvents = MutableSharedFlow<Intent>(extraBufferCapacity = 4)
    val consentLaunchEvents: SharedFlow<Intent> = _consentLaunchEvents.asSharedFlow()

    fun canRequestPackageInstalls(): Boolean = verifier.canRequestPackageInstalls()

    fun createManageUnknownSourcesIntent(): Intent = sessionDriver.createManageUnknownSourcesIntent()

    fun resetState() {
        _installState.value = ApkInstallState.Idle
    }

    fun markConsentLaunchFailed(reason: String) {
        _installState.value = ApkInstallState.Failed(
            reason = reason.ifBlank { "Unable to launch Android package installer confirmation." },
            kind = InstallErrorKind.GENERIC_FAILURE
        )
    }

    suspend fun installVerifiedApk(
        apkFilePath: String,
        manifest: RemoteVersionManifest,
        expectedPackageName: String = BuildConfig.APPLICATION_ID
    ): ApkInstallState {
        if (!verifier.canRequestPackageInstalls()) {
            val permNeeded = ApkInstallState.NeedsInstallPermission
            _installState.value = permNeeded
            return permNeeded
        }

        val apkFile = File(apkFilePath)
        val installedCode = verifier.getInstalledVersionCode()
        when (val precheck = verifier.verifyArchiveCompatibility(apkFile, expectedPackageName, installedCode)) {
            is ArchivePrecheckResult.Failure -> {
                val failed = ApkInstallState.Failed(
                    reason = precheck.reason,
                    kind = precheck.kind
                )
                _installState.value = failed
                return failed
            }
            is ArchivePrecheckResult.Valid -> Unit
        }

        _installState.value = ApkInstallState.LaunchingInstaller
        return try {
            sessionDriver.commitApkSession(
                apkFile = apkFile,
                expectedVersionCode = manifest.versionCode,
                expectedVersionName = manifest.versionName
            )
            val awaiting = ApkInstallState.AwaitingUserConsent(manifest.versionName)
            _installState.value = awaiting
            awaiting
        } catch (t: Throwable) {
            val failed = ApkInstallState.Failed(
                reason = t.message ?: "Failed to initiate Android PackageInstaller session.",
                kind = InstallErrorKind.GENERIC_FAILURE
            )
            _installState.value = failed
            failed
        }
    }

    fun handleInstallCallback(
        status: Int,
        statusMessage: String?,
        confirmIntent: Intent?,
        expectedVersionCode: Int,
        expectedVersionName: String
    ) {
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                _installState.value = ApkInstallState.AwaitingUserConsent(expectedVersionName)
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    val emitted = _consentLaunchEvents.tryEmit(confirmIntent)
                    if (!emitted) {
                        sessionDriver.launchConsentFallback(confirmIntent)
                    }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                val nowInstalled = verifier.getInstalledVersionCode()
                if (nowInstalled >= expectedVersionCode.toLong()) {
                    _installState.value = ApkInstallState.Installed(expectedVersionName)
                } else {
                    _installState.value = ApkInstallState.Failed(
                        reason = "Android reported session completion, but installed versionCode ($nowInstalled) did not advance to $expectedVersionCode.",
                        kind = InstallErrorKind.GENERIC_FAILURE
                    )
                }
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                _installState.value = ApkInstallState.Cancelled(
                    message = "Update installation was cancelled."
                )
            }
            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                _installState.value = ApkInstallState.Failed(
                    reason = statusMessage?.takeIf { it.isNotBlank() }
                        ?: "APK signature mismatch or conflicting package certificate.",
                    kind = InstallErrorKind.SIGNATURE_MISMATCH
                )
            }
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> {
                _installState.value = ApkInstallState.Failed(
                    reason = statusMessage?.takeIf { it.isNotBlank() }
                        ?: "This APK is incompatible with your device ABI or Android OS version.",
                    kind = InstallErrorKind.INCOMPATIBLE_APK
                )
            }
            PackageInstaller.STATUS_FAILURE_INVALID -> {
                _installState.value = ApkInstallState.Failed(
                    reason = statusMessage?.takeIf { it.isNotBlank() }
                        ?: "Downloaded APK package could not be parsed by Android.",
                    kind = InstallErrorKind.PARSE_ERROR
                )
            }
            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                _installState.value = ApkInstallState.Failed(
                    reason = statusMessage?.takeIf { it.isNotBlank() }
                        ?: "Insufficient device storage to install this update.",
                    kind = InstallErrorKind.INSUFFICIENT_STORAGE
                )
            }
            else -> {
                _installState.value = ApkInstallState.Failed(
                    reason = statusMessage?.takeIf { it.isNotBlank() }
                        ?: "APK installation failed (status $status).",
                    kind = InstallErrorKind.GENERIC_FAILURE
                )
            }
        }
    }
}

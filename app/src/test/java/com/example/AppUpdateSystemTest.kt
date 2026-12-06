package com.example

import android.content.Intent
import android.content.pm.PackageInstaller
import com.example.update.checker.AppBuildInfoProvider
import com.example.update.checker.ManifestFetchResponse
import com.example.update.checker.UpdateCacheStore
import com.example.update.checker.VersionChecker
import com.example.update.checker.VersionManifestFetcher
import com.example.update.downloader.ApkBinaryFetcher
import com.example.update.downloader.ApkDownloader
import com.example.update.downloader.ApkUpdateStorage
import com.example.update.downloader.RemoteApkStream
import com.example.update.installer.ApkInstaller
import com.example.update.installer.ArchivePrecheckResult
import com.example.update.installer.PackageArchiveVerifier
import com.example.update.installer.PackageInstallerSessionDriver
import com.example.update.model.ApkDownloadState
import com.example.update.model.ApkInstallState
import com.example.update.model.CachedUpdateRecord
import com.example.update.model.DownloadErrorKind
import com.example.update.model.GitHubReleaseDto
import com.example.update.model.InstallErrorKind
import com.example.update.model.RemoteVersionManifest
import com.example.update.model.UpdateAvailability
import com.example.update.model.UpdateErrorKind
import com.example.update.model.UpdateRepoConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.security.MessageDigest

class AppUpdateSystemTest {

    private class FakeBuildInfoProvider(
        override var installedVersionCode: Int = 1,
        override var installedVersionName: String = "1.0",
        override val applicationId: String = "com.aistudio.blackmessenger.yxz94k"
    ) : AppBuildInfoProvider

    private class FakeCacheStore(
        initialOwner: String = "iyeasin722",
        initialRepo: String = "BLACK-MESSENGER",
        initialBranch: String = "main"
    ) : UpdateCacheStore {
        private val repoFlow = MutableStateFlow(UpdateRepoConfig(initialOwner, initialRepo, initialBranch))
        private val cacheFlow = MutableStateFlow(CachedUpdateRecord())

        override val repoConfigFlow: Flow<UpdateRepoConfig> = repoFlow
        override val cacheRecordFlow: Flow<CachedUpdateRecord> = cacheFlow

        override suspend fun getRepoConfig(): UpdateRepoConfig = repoFlow.value

        override suspend fun setRepoConfig(owner: String, repo: String, branch: String) {
            repoFlow.value = UpdateRepoConfig(owner.trim(), repo.trim(), branch.trim())
            cacheFlow.value = CachedUpdateRecord()
        }

        override suspend fun getCacheRecord(): CachedUpdateRecord = cacheFlow.value

        override suspend fun saveCachedManifest(
            manifestJson: String,
            etag: String?,
            checkedAtEpochMs: Long,
            repoSlug: String
        ) {
            cacheFlow.value = cacheFlow.value.copy(
                manifestJson = manifestJson,
                etag = etag,
                lastCheckedEpochMs = checkedAtEpochMs,
                lastRepoSlug = repoSlug
            )
        }

        override suspend fun updateLastChecked(checkedAtEpochMs: Long, repoSlug: String) {
            cacheFlow.value = cacheFlow.value.copy(
                lastCheckedEpochMs = checkedAtEpochMs,
                lastRepoSlug = repoSlug
            )
        }

        override suspend fun setDismissedVersionCode(versionCode: Int) {
            cacheFlow.value = cacheFlow.value.copy(dismissedVersionCode = versionCode)
        }

        override suspend fun setNotifiedVersionCode(versionCode: Int) {
            cacheFlow.value = cacheFlow.value.copy(notifiedVersionCode = versionCode)
        }
    }

    private class FakeManifestFetcher : VersionManifestFetcher {
        var nextHandler: (String, String?) -> ManifestFetchResponse = { _, _ ->
            ManifestFetchResponse(statusCode = 404)
        }
        var callCount = 0

        override suspend fun fetchVersionJson(url: String, etag: String?): ManifestFetchResponse {
            callCount++
            return nextHandler(url, etag)
        }

        override suspend fun fetchLatestReleaseMetadata(url: String): GitHubReleaseDto? = null
    }

    private class TempApkStorage : ApkUpdateStorage {
        private val dir: File = Files.createTempDirectory("black_apk_update_test").toFile()

        override fun updatesDirectory(): File = dir

        override fun resolveSafeApkFile(versionName: String, versionCode: Int): File =
            File(dir, "BLACK-MESSENGER-v$versionName-$versionCode.apk")

        override fun resolveSafePartialFile(versionName: String, versionCode: Int): File =
            File(dir, "BLACK-MESSENGER-v$versionName-$versionCode.apk.part")

        override fun deleteIfExists(file: File) {
            if (file.exists()) file.delete()
        }

        override fun cleanupStaleFiles(keepFileName: String?) {
            dir.listFiles()?.forEach { f ->
                if (f.name != keepFileName) f.delete()
            }
        }
    }

    private class FakePackageArchiveVerifier : PackageArchiveVerifier {
        var installPermissionGranted = true
        var currentInstalledCode = 1L
        var nextPrecheckResult: ArchivePrecheckResult = ArchivePrecheckResult.Valid(
            packageName = "com.aistudio.blackmessenger.yxz94k",
            versionCode = 2L,
            versionName = "1.0.1",
            certSha256Hex = setOf("abc")
        )

        override fun canRequestPackageInstalls(): Boolean = installPermissionGranted
        override fun getInstalledVersionCode(): Long = currentInstalledCode
        override fun verifyArchiveCompatibility(
            apkFile: File,
            expectedPackageName: String,
            installedVersionCode: Long
        ): ArchivePrecheckResult = nextPrecheckResult
    }

    private class FakeInstallerDriver : PackageInstallerSessionDriver {
        var committedCount = 0
        override fun createManageUnknownSourcesIntent(): Intent = Intent()
        override fun launchConsentFallback(confirmIntent: Intent) {}
        override suspend fun commitApkSession(
            apkFile: File,
            expectedVersionCode: Int,
            expectedVersionName: String
        ) {
            committedCount++
        }
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun `no update available returns UpToDate when remote versionCode is not higher`() = runTest {
        val fetcher = FakeManifestFetcher().apply {
            nextHandler = { _, _ ->
                ManifestFetchResponse(
                    statusCode = 200,
                    etag = "\"v1\"",
                    body = """
                        {
                          "versionCode": 1,
                          "versionName": "1.0",
                          "apkUrl": "",
                          "sha256": "",
                          "mandatory": false,
                          "minSupportedVersion": 1,
                          "changelog": ["Initial release"]
                        }
                    """.trimIndent()
                )
            }
        }
        val checker = VersionChecker(fetcher, FakeCacheStore(), FakeBuildInfoProvider(installedVersionCode = 1))

        val result = checker.checkForUpdates(forceRefresh = true, nowEpochMs = 1_000L)
        assertTrue(result is UpdateAvailability.UpToDate)
        val upToDate = result as UpdateAvailability.UpToDate
        assertEquals(1, upToDate.installedVersionCode)
        assertEquals("1.0", upToDate.installedVersionName)
    }

    @Test
    fun `new update available detects higher versionCode, mandatory block, and respects request cooldown`() = runTest {
        val validSha = "a".repeat(64)
        val fetcher = FakeManifestFetcher().apply {
            nextHandler = { _, _ ->
                ManifestFetchResponse(
                    statusCode = 200,
                    etag = "\"v2\"",
                    body = """
                        {
                          "versionCode": 3,
                          "versionName": "1.0.2",
                          "apkUrl": "https://github.com/iyeasin722/BLACK-MESSENGER/releases/download/v1.0.2/BLACK-MESSENGER-v1.0.2.apk",
                          "sha256": "$validSha",
                          "mandatory": true,
                          "minSupportedVersion": 2,
                          "changelog": ["Critical WebRTC fix"]
                        }
                    """.trimIndent()
                )
            }
        }
        val checker = VersionChecker(fetcher, FakeCacheStore(), FakeBuildInfoProvider(installedVersionCode = 1))

        val first = checker.checkForUpdates(forceRefresh = false, nowEpochMs = 10_000L)
        assertTrue(first is UpdateAvailability.UpdateAvailable)
        val avail = first as UpdateAvailability.UpdateAvailable
        assertTrue(avail.isMandatoryBlocked)
        assertEquals("1.0.2", avail.manifest.versionName)
        assertEquals(1, fetcher.callCount)

        // Within cooldown: should reuse cache without hitting GitHub again
        val second = checker.checkForUpdates(forceRefresh = false, nowEpochMs = 20_000L)
        assertTrue(second is UpdateAvailability.UpdateAvailable)
        assertTrue((second as UpdateAvailability.UpdateAvailable).fromCache)
        assertEquals(1, fetcher.callCount)
    }

    @Test
    fun `github unavailable, rate limited, and invalid version json produce clear honest errors`() = runTest {
        val fetcher = FakeManifestFetcher()
        val checker = VersionChecker(fetcher, FakeCacheStore(), FakeBuildInfoProvider(installedVersionCode = 1))

        // 1. Offline IOException
        fetcher.nextHandler = { _, _ -> throw IOException("No route to host") }
        val offline = checker.checkForUpdates(forceRefresh = true)
        assertTrue(offline is UpdateAvailability.Error)
        assertEquals(UpdateErrorKind.OFFLINE, (offline as UpdateAvailability.Error).kind)

        // 2. GitHub Rate Limit (429 / 403)
        fetcher.nextHandler = { _, _ -> ManifestFetchResponse(statusCode = 429) }
        val rateLimited = checker.checkForUpdates(forceRefresh = true)
        assertEquals(UpdateErrorKind.RATE_LIMITED, (rateLimited as UpdateAvailability.Error).kind)

        // 3. Invalid JSON
        fetcher.nextHandler = { _, _ -> ManifestFetchResponse(statusCode = 200, body = "{not-valid-json") }
        val invalidJson = checker.checkForUpdates(forceRefresh = true)
        assertEquals(UpdateErrorKind.INVALID_MANIFEST, (invalidJson as UpdateAvailability.Error).kind)

        // 4. Placeholder or untrusted http URL refused
        fetcher.nextHandler = { _, _ ->
            ManifestFetchResponse(
                statusCode = 200,
                body = """
                    {
                      "versionCode": 2,
                      "versionName": "1.0.1",
                      "apkUrl": "http://evil.example.com/fake.apk",
                      "sha256": "${"b".repeat(64)}"
                    }
                """.trimIndent()
            )
        }
        val badUrl = checker.checkForUpdates(forceRefresh = true)
        assertEquals(UpdateErrorKind.INVALID_URL, (badUrl as UpdateAvailability.Error).kind)
    }

    @Test
    fun `apk downloader succeeds with matching sha256 and deletes file on checksum mismatch or interruption`() = runTest {
        val payload = "SIGNED-BLACK-MESSENGER-APK-BINARY-PAYLOAD".toByteArray()
        val validSha = sha256Hex(payload)
        val storage = TempApkStorage()
        val repoConfig = UpdateRepoConfig("iyeasin722", "BLACK-MESSENGER", "main")
        val manifest = RemoteVersionManifest(
            versionCode = 2,
            versionName = "1.0.1",
            apkUrl = "https://github.com/iyeasin722/BLACK-MESSENGER/releases/download/v1.0.1/BLACK-MESSENGER-v1.0.1.apk",
            sha256 = validSha,
            fileSizeBytes = payload.size.toLong()
        )

        // 1. Interrupted download deletes partial file
        val interruptedFetcher = object : ApkBinaryFetcher {
            override suspend fun openApkStream(apkUrl: String): RemoteApkStream {
                val brokenStream = object : InputStream() {
                    var sent = false
                    override fun read(): Int = -1
                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        if (!sent) {
                            sent = true
                            b[off] = 1
                            return 1
                        }
                        throw IOException("Connection reset by peer")
                    }
                }
                return RemoteApkStream(payload.size.toLong(), brokenStream, AutoCloseable {})
            }
        }
        val interruptedDownloader = ApkDownloader(interruptedFetcher, storage)
        val interruptedResult = interruptedDownloader.downloadVerifiedApk(manifest, repoConfig)
        assertTrue(interruptedResult is ApkDownloadState.Failed)
        assertEquals(DownloadErrorKind.NETWORK_INTERRUPTED, (interruptedResult as ApkDownloadState.Failed).kind)
        assertFalse(storage.resolveSafePartialFile("1.0.1", 2).exists())

        // 2. Invalid SHA-256 deletes downloaded artifact
        val badHashManifest = manifest.copy(sha256 = "f".repeat(64))
        val validFetcher = object : ApkBinaryFetcher {
            override suspend fun openApkStream(apkUrl: String): RemoteApkStream {
                return RemoteApkStream(payload.size.toLong(), ByteArrayInputStream(payload), AutoCloseable {})
            }
        }
        val mismatchDownloader = ApkDownloader(validFetcher, storage)
        val mismatchResult = mismatchDownloader.downloadVerifiedApk(badHashManifest, repoConfig)
        assertTrue(mismatchResult is ApkDownloadState.Failed)
        assertEquals(DownloadErrorKind.CHECKSUM_MISMATCH, (mismatchResult as ApkDownloadState.Failed).kind)
        assertFalse(storage.resolveSafeApkFile("1.0.1", 2).exists())
        assertFalse(storage.resolveSafePartialFile("1.0.1", 2).exists())

        // 3. Valid download succeeds and verifies SHA-256
        val goodDownloader = ApkDownloader(validFetcher, storage)
        val success = goodDownloader.downloadVerifiedApk(manifest, repoConfig)
        assertTrue(success is ApkDownloadState.ReadyToInstall)
        val ready = success as ApkDownloadState.ReadyToInstall
        assertEquals(validSha, ready.sha256)
        assertTrue(File(ready.apkFilePath).exists())
    }

    @Test
    fun `apk installer detects signature mismatch, user cancellation, and verified install success`() = runTest {
        val verifier = FakePackageArchiveVerifier()
        val driver = FakeInstallerDriver()
        val installer = ApkInstaller(verifier, driver)
        val apkFile = Files.createTempFile("test_update", ".apk").toFile().apply {
            writeText("apk-bytes")
        }
        val manifest = RemoteVersionManifest(
            versionCode = 2,
            versionName = "1.0.1",
            apkUrl = "https://github.com/iyeasin722/BLACK-MESSENGER/releases/download/v1.0.1/BLACK-MESSENGER-v1.0.1.apk",
            sha256 = "c".repeat(64)
        )

        // 1. Pre-flight signature mismatch
        verifier.nextPrecheckResult = ArchivePrecheckResult.Failure(
            kind = InstallErrorKind.SIGNATURE_MISMATCH,
            reason = "APK signature mismatch"
        )
        val mismatch = installer.installVerifiedApk(apkFile.absolutePath, manifest)
        assertTrue(mismatch is ApkInstallState.Failed)
        assertEquals(InstallErrorKind.SIGNATURE_MISMATCH, (mismatch as ApkInstallState.Failed).kind)
        assertEquals(0, driver.committedCount)

        // 2. Valid pre-flight launches PackageInstaller consent flow
        verifier.nextPrecheckResult = ArchivePrecheckResult.Valid(
            packageName = "com.aistudio.blackmessenger.yxz94k",
            versionCode = 2L,
            versionName = "1.0.1",
            certSha256Hex = setOf("abc")
        )
        val launched = installer.installVerifiedApk(apkFile.absolutePath, manifest)
        assertTrue(launched is ApkInstallState.AwaitingUserConsent)
        assertEquals(1, driver.committedCount)

        // 3. User cancels installation
        installer.handleInstallCallback(
            status = PackageInstaller.STATUS_FAILURE_ABORTED,
            statusMessage = "User cancelled",
            confirmIntent = null,
            expectedVersionCode = 2,
            expectedVersionName = "1.0.1"
        )
        assertTrue(installer.installState.value is ApkInstallState.Cancelled)

        // 4. STATUS_SUCCESS without installed versionCode advancing does NOT falsely claim updated
        verifier.currentInstalledCode = 1L
        installer.handleInstallCallback(
            status = PackageInstaller.STATUS_SUCCESS,
            statusMessage = null,
            confirmIntent = null,
            expectedVersionCode = 2,
            expectedVersionName = "1.0.1"
        )
        assertTrue(installer.installState.value is ApkInstallState.Failed)

        // 5. Successful update over older version once installed versionCode advances to 2
        verifier.currentInstalledCode = 2L
        installer.handleInstallCallback(
            status = PackageInstaller.STATUS_SUCCESS,
            statusMessage = null,
            confirmIntent = null,
            expectedVersionCode = 2,
            expectedVersionName = "1.0.1"
        )
        assertTrue(installer.installState.value is ApkInstallState.Installed)
        assertEquals("1.0.1", (installer.installState.value as ApkInstallState.Installed).versionName)
    }

    @Test
    fun `authoritative github repository config resolves iyeasin722 BLACK-MESSENGER main urls`() {
        val config = UpdateRepoConfig()
        assertTrue(config.isConfigured)
        assertEquals("iyeasin722", config.normalizedOwner)
        assertEquals("BLACK-MESSENGER", config.normalizedRepo)
        assertEquals("main", config.normalizedBranch)
        assertEquals("https://github.com/iyeasin722/BLACK-MESSENGER", config.repositoryWebUrl)
        assertEquals(
            "https://raw.githubusercontent.com/iyeasin722/BLACK-MESSENGER/main/version.json",
            config.versionJsonRawUrl
        )
        assertEquals(
            "https://github.com/iyeasin722/BLACK-MESSENGER/releases/download/v1.0.1/BLACK-MESSENGER-v1.0.1.apk",
            config.targetReleaseApkUrl()
        )
        assertTrue(
            VersionChecker.isTrustedGitHubApkUrl(
                "https://github.com/iyeasin722/BLACK-MESSENGER/releases/download/v1.0.1/BLACK-MESSENGER-v1.0.1.apk",
                config
            )
        )
        assertFalse(
            VersionChecker.isTrustedGitHubApkUrl(
                "https://github.com/other-owner/BLACK-MESSENGER/releases/download/v1.0.1/BLACK-MESSENGER-v1.0.1.apk",
                config
            )
        )
    }

    @Test
    fun `apk installer markConsentLaunchFailed moves state to Failed with GENERIC_FAILURE`() {
        val installer = ApkInstaller(FakePackageArchiveVerifier(), FakeInstallerDriver())

        installer.markConsentLaunchFailed("No activity found to handle install confirmation")

        val state = installer.installState.value
        assertTrue(state is ApkInstallState.Failed)
        val failed = state as ApkInstallState.Failed
        assertEquals(InstallErrorKind.GENERIC_FAILURE, failed.kind)
        assertEquals("No activity found to handle install confirmation", failed.reason)
    }

    @Test
    fun `apk downloader cleans up partial file and resets to Idle when cancelled mid-stream`() = runTest {
        val payload = "PARTIAL-APK-BYTES".toByteArray()
        val storage = TempApkStorage()
        val repoConfig = UpdateRepoConfig("iyeasin722", "BLACK-MESSENGER", "main")
        val manifest = RemoteVersionManifest(
            versionCode = 2,
            versionName = "1.0.1",
            apkUrl = "https://github.com/iyeasin722/BLACK-MESSENGER/releases/download/v1.0.1/BLACK-MESSENGER-v1.0.1.apk",
            sha256 = sha256Hex(payload),
            fileSizeBytes = payload.size.toLong()
        )

        var downloadJob: Job? = null
        val cancellingFetcher = object : ApkBinaryFetcher {
            override suspend fun openApkStream(apkUrl: String): RemoteApkStream {
                val stream = object : InputStream() {
                    private var chunks = 0
                    override fun read(): Int = -1
                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        chunks++
                        b[off] = payload[0]
                        if (chunks == 1) {
                            downloadJob?.cancel()
                        }
                        return 1
                    }
                }
                return RemoteApkStream(payload.size.toLong(), stream, AutoCloseable {})
            }
        }

        val downloader = ApkDownloader(cancellingFetcher, storage)
        downloadJob = launch {
            downloader.downloadVerifiedApk(manifest, repoConfig)
        }
        downloadJob.join()

        assertTrue(downloadJob.isCancelled)
        assertTrue(downloader.state.value is ApkDownloadState.Idle)
        assertFalse(storage.resolveSafePartialFile("1.0.1", 2).exists())
        assertFalse(storage.resolveSafeApkFile("1.0.1", 2).exists())
    }

    @Test
    fun `apk installer handleInstallCallback transitions to AwaitingUserConsent on pending user action`() {
        val installer = ApkInstaller(FakePackageArchiveVerifier(), FakeInstallerDriver())

        installer.handleInstallCallback(
            status = PackageInstaller.STATUS_PENDING_USER_ACTION,
            statusMessage = null,
            confirmIntent = null,
            expectedVersionCode = 2,
            expectedVersionName = "1.0.1"
        )

        val state = installer.installState.value
        assertTrue(state is ApkInstallState.AwaitingUserConsent)
        assertEquals("1.0.1", (state as ApkInstallState.AwaitingUserConsent).versionName)
    }
}

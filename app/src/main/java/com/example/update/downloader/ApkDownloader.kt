package com.example.update.downloader

import android.content.Context
import com.example.BuildConfig
import com.example.update.checker.VersionChecker
import com.example.update.model.ApkDownloadState
import com.example.update.model.DownloadErrorKind
import com.example.update.model.RemoteVersionManifest
import com.example.update.model.UpdateRepoConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

data class RemoteApkStream(
    val contentLengthBytes: Long?,
    val stream: InputStream,
    val closeable: AutoCloseable
)

interface ApkBinaryFetcher {
    suspend fun openApkStream(apkUrl: String): RemoteApkStream
}

@Singleton
class OkHttpApkBinaryFetcher @Inject constructor(
    okHttpClient: OkHttpClient
) : ApkBinaryFetcher {
    private val streamingClient: OkHttpClient = okHttpClient.newBuilder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    override suspend fun openApkStream(apkUrl: String): RemoteApkStream = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(apkUrl)
            .header("User-Agent", "BLACK-MESSENGER-Android/${BuildConfig.VERSION_NAME}")
            .build()
        val response = streamingClient.newCall(request).execute()
        if (!response.isSuccessful) {
            response.close()
            throw IOException("GitHub Release returned HTTP ${response.code}")
        }
        val body = response.body ?: run {
            response.close()
            throw IOException("Empty APK response body")
        }
        val contentLength = body.contentLength().takeIf { it > 0L }
        RemoteApkStream(
            contentLengthBytes = contentLength,
            stream = body.byteStream(),
            closeable = response
        )
    }
}

interface ApkUpdateStorage {
    fun updatesDirectory(): File
    fun resolveSafeApkFile(versionName: String, versionCode: Int): File
    fun resolveSafePartialFile(versionName: String, versionCode: Int): File
    fun deleteIfExists(file: File)
    fun cleanupStaleFiles(keepFileName: String? = null)
}

@Singleton
class AndroidApkUpdateStorage @Inject constructor(
    @ApplicationContext private val context: Context
) : ApkUpdateStorage {

    override fun updatesDirectory(): File {
        return File(context.filesDir, "updates").apply { mkdirs() }
    }

    override fun resolveSafeApkFile(versionName: String, versionCode: Int): File {
        val sanitizedName = sanitizeSegment(versionName)
        return confinedFile("BLACK-MESSENGER-v$sanitizedName-$versionCode.apk")
    }

    override fun resolveSafePartialFile(versionName: String, versionCode: Int): File {
        val sanitizedName = sanitizeSegment(versionName)
        return confinedFile("BLACK-MESSENGER-v$sanitizedName-$versionCode.apk.part")
    }

    override fun deleteIfExists(file: File) {
        if (file.exists()) {
            file.delete()
        }
    }

    override fun cleanupStaleFiles(keepFileName: String?) {
        val dir = updatesDirectory()
        val basePath = dir.canonicalPath + File.separator
        dir.listFiles()?.forEach { candidate ->
            if (candidate.canonicalPath.startsWith(basePath) && candidate.name != keepFileName) {
                candidate.delete()
            }
        }
    }

    private fun confinedFile(fileName: String): File {
        val dir = updatesDirectory()
        val target = File(dir, fileName)
        val dirCanonical = dir.canonicalPath + File.separator
        val targetCanonical = target.canonicalPath
        require(targetCanonical.startsWith(dirCanonical)) {
            "Unsafe update artifact path outside updates directory"
        }
        return target
    }

    private fun sanitizeSegment(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .trim('_')
            .ifBlank { "update" }
    }
}

object Sha256Verifier {
    fun computeSha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun constantTimeEquals(expectedHex: String, actualHex: String): Boolean {
        val a = expectedHex.trim().lowercase().toByteArray(Charsets.UTF_8)
        val b = actualHex.trim().lowercase().toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(a, b)
    }
}

@Singleton
class ApkDownloader @Inject constructor(
    private val fetcher: ApkBinaryFetcher,
    private val storage: ApkUpdateStorage
) {
    private val downloadMutex = Mutex()
    private val _state = MutableStateFlow<ApkDownloadState>(ApkDownloadState.Idle)
    val state: StateFlow<ApkDownloadState> = _state.asStateFlow()

    @Volatile
    private var activeApkUrl: String? = null

    fun reset() {
        if (!downloadMutex.isLocked) {
            _state.value = ApkDownloadState.Idle
        }
    }

    suspend fun downloadVerifiedApk(
        manifest: RemoteVersionManifest,
        repoConfig: UpdateRepoConfig
    ): ApkDownloadState {
        if (!VersionChecker.isTrustedGitHubApkUrl(manifest.apkUrl, repoConfig)) {
            val failed = ApkDownloadState.Failed(
                reason = "Blocked download: APK URL must be HTTPS and hosted on GitHub Releases.",
                kind = DownloadErrorKind.INVALID_URL
            )
            _state.value = failed
            return failed
        }

        if (!VersionChecker.isValidSha256Hex(manifest.sha256)) {
            val failed = ApkDownloadState.Failed(
                reason = "Blocked download: release manifest is missing a valid SHA-256 hash.",
                kind = DownloadErrorKind.CHECKSUM_MISMATCH
            )
            _state.value = failed
            return failed
        }

        if (downloadMutex.isLocked && activeApkUrl == manifest.apkUrl) {
            // Prevent duplicate concurrent downloads of the same release artifact
            return _state.value
        }

        return downloadMutex.withLock {
            activeApkUrl = manifest.apkUrl
            try {
                val targetFile = storage.resolveSafeApkFile(manifest.versionName, manifest.versionCode)
                val partFile = storage.resolveSafePartialFile(manifest.versionName, manifest.versionCode)

                // Reuse already-downloaded APK only if its SHA-256 passes verification
                if (targetFile.exists() && targetFile.length() > 0L) {
                    val existingHash = withContext(Dispatchers.IO) {
                        runCatching { Sha256Verifier.computeSha256Hex(targetFile) }.getOrNull()
                    }
                    if (existingHash != null && Sha256Verifier.constantTimeEquals(manifest.sha256, existingHash)) {
                        val ready = ApkDownloadState.ReadyToInstall(
                            apkFilePath = targetFile.absolutePath,
                            fileSizeBytes = targetFile.length(),
                            sha256 = existingHash,
                            manifest = manifest
                        )
                        _state.value = ready
                        return@withLock ready
                    } else {
                        storage.deleteIfExists(targetFile)
                    }
                }

                storage.deleteIfExists(partFile)
                _state.value = ApkDownloadState.Downloading(
                    downloadedBytes = 0L,
                    totalBytes = manifest.fileSizeBytes,
                    progressPercent = 0
                )

                val remote = withContext(Dispatchers.IO) {
                    fetcher.openApkStream(manifest.apkUrl)
                }

                val expectedTotalBytes = remote.contentLengthBytes ?: manifest.fileSizeBytes
                var downloadedBytes = 0L

                withContext(Dispatchers.IO) {
                    remote.closeable.use {
                        remote.stream.use { input ->
                            FileOutputStream(partFile).use { output ->
                                val buffer = ByteArray(16 * 1024)
                                var lastReportedPercent = -1
                                var lastReportTimeMs = 0L
                                while (true) {
                                    coroutineContext.ensureActive()
                                    val read = input.read(buffer)
                                    if (read == -1) break
                                    output.write(buffer, 0, read)
                                    downloadedBytes += read
                                    val percent = if (expectedTotalBytes != null && expectedTotalBytes > 0L) {
                                        ((downloadedBytes * 100L) / expectedTotalBytes).toInt().coerceIn(0, 100)
                                    } else {
                                        0
                                    }
                                    val now = System.currentTimeMillis()
                                    if (percent != lastReportedPercent || now - lastReportTimeMs >= 150L) {
                                        lastReportedPercent = percent
                                        lastReportTimeMs = now
                                        _state.value = ApkDownloadState.Downloading(
                                            downloadedBytes = downloadedBytes,
                                            totalBytes = expectedTotalBytes,
                                            progressPercent = percent
                                        )
                                    }
                                }
                                output.flush()
                            }
                        }
                    }
                }

                if (downloadedBytes <= 0L || (remote.contentLengthBytes != null && downloadedBytes != remote.contentLengthBytes)) {
                    storage.deleteIfExists(partFile)
                    val incomplete = ApkDownloadState.Failed(
                        reason = "Download incomplete ($downloadedBytes bytes received). Incomplete file deleted.",
                        kind = DownloadErrorKind.NETWORK_INTERRUPTED
                    )
                    _state.value = incomplete
                    return@withLock incomplete
                }

                _state.value = ApkDownloadState.VerifyingChecksum(totalBytes = downloadedBytes)
                val actualSha256 = withContext(Dispatchers.IO) {
                    Sha256Verifier.computeSha256Hex(partFile)
                }

                if (!Sha256Verifier.constantTimeEquals(manifest.sha256, actualSha256)) {
                    storage.deleteIfExists(partFile)
                    storage.deleteIfExists(targetFile)
                    val mismatch = ApkDownloadState.Failed(
                        reason = "SHA-256 verification failed. The downloaded APK was deleted for security.",
                        kind = DownloadErrorKind.CHECKSUM_MISMATCH
                    )
                    _state.value = mismatch
                    return@withLock mismatch
                }

                if (targetFile.exists()) {
                    storage.deleteIfExists(targetFile)
                }
                val renamed = partFile.renameTo(targetFile)
                if (!renamed) {
                    storage.deleteIfExists(partFile)
                    val storageErr = ApkDownloadState.Failed(
                        reason = "Unable to finalize verified APK file in app storage.",
                        kind = DownloadErrorKind.STORAGE_FAILURE
                    )
                    _state.value = storageErr
                    return@withLock storageErr
                }

                storage.cleanupStaleFiles(keepFileName = targetFile.name)
                val ready = ApkDownloadState.ReadyToInstall(
                    apkFilePath = targetFile.absolutePath,
                    fileSizeBytes = targetFile.length(),
                    sha256 = actualSha256,
                    manifest = manifest
                )
                _state.value = ready
                ready
            } catch (ce: CancellationException) {
                storage.deleteIfExists(storage.resolveSafePartialFile(manifest.versionName, manifest.versionCode))
                _state.value = ApkDownloadState.Idle
                throw ce
            } catch (t: Throwable) {
                storage.deleteIfExists(storage.resolveSafePartialFile(manifest.versionName, manifest.versionCode))
                val failed = ApkDownloadState.Failed(
                    reason = t.message ?: "APK download interrupted. Tap Retry to try again.",
                    kind = DownloadErrorKind.NETWORK_INTERRUPTED
                )
                _state.value = failed
                failed
            } finally {
                activeApkUrl = null
            }
        }
    }
}

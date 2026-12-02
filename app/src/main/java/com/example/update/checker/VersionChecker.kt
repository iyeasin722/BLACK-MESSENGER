package com.example.update.checker

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.BuildConfig
import com.example.update.model.CachedUpdateRecord
import com.example.update.model.GitHubReleaseDto
import com.example.update.model.RemoteVersionManifest
import com.example.update.model.UpdateAvailability
import com.example.update.model.UpdateErrorKind
import com.example.update.model.UpdateRepoConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

data class ManifestFetchResponse(
    val statusCode: Int,
    val body: String? = null,
    val etag: String? = null,
    val rateLimitResetEpochSec: Long? = null,
    val notModified: Boolean = false
)

interface VersionManifestFetcher {
    suspend fun fetchVersionJson(url: String, etag: String?): ManifestFetchResponse
    suspend fun fetchLatestReleaseMetadata(url: String): GitHubReleaseDto?
}

interface UpdateCacheStore {
    val repoConfigFlow: Flow<UpdateRepoConfig>
    val cacheRecordFlow: Flow<CachedUpdateRecord>
    suspend fun getRepoConfig(): UpdateRepoConfig
    suspend fun setRepoConfig(
        owner: String,
        repo: String,
        branch: String = UpdateRepoConfig.DEFAULT_BRANCH
    )
    suspend fun getCacheRecord(): CachedUpdateRecord
    suspend fun saveCachedManifest(
        manifestJson: String,
        etag: String?,
        checkedAtEpochMs: Long,
        repoSlug: String
    )
    suspend fun updateLastChecked(checkedAtEpochMs: Long, repoSlug: String)
    suspend fun setDismissedVersionCode(versionCode: Int)
    suspend fun setNotifiedVersionCode(versionCode: Int)
}

interface AppBuildInfoProvider {
    val installedVersionCode: Int
    val installedVersionName: String
    val applicationId: String
}

@Singleton
class DefaultAppBuildInfoProvider @Inject constructor() : AppBuildInfoProvider {
    override val installedVersionCode: Int = BuildConfig.VERSION_CODE
    override val installedVersionName: String = BuildConfig.VERSION_NAME
    override val applicationId: String = BuildConfig.APPLICATION_ID
}

@Singleton
class OkHttpVersionManifestFetcher @Inject constructor(
    private val okHttpClient: OkHttpClient
) : VersionManifestFetcher {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun fetchVersionJson(url: String, etag: String?): ManifestFetchResponse =
        withContext(Dispatchers.IO) {
            val requestBuilder = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "BLACK-MESSENGER-Android/${BuildConfig.VERSION_NAME}")
            if (!etag.isNullOrBlank()) {
                requestBuilder.header("If-None-Match", etag)
            }
            okHttpClient.newCall(requestBuilder.build()).execute().use { response ->
                val resetSec = response.header("X-RateLimit-Reset")?.toLongOrNull()
                if (response.code == 304) {
                    return@withContext ManifestFetchResponse(
                        statusCode = 304,
                        etag = response.header("ETag") ?: etag,
                        rateLimitResetEpochSec = resetSec,
                        notModified = true
                    )
                }
                val rawBody = response.body?.string()
                ManifestFetchResponse(
                    statusCode = response.code,
                    body = rawBody,
                    etag = response.header("ETag"),
                    rateLimitResetEpochSec = resetSec,
                    notModified = false
                )
            }
        }

    override suspend fun fetchLatestReleaseMetadata(url: String): GitHubReleaseDto? =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "BLACK-MESSENGER-Android/${BuildConfig.VERSION_NAME}")
                    .build()
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val body = response.body?.string() ?: return@use null
                    json.decodeFromString<GitHubReleaseDto>(body)
                }
            }.getOrNull()
        }
}

@Singleton
class DataStoreUpdateCacheStore @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : UpdateCacheStore {

    override val repoConfigFlow: Flow<UpdateRepoConfig> = dataStore.data.map { prefs ->
        val defaultOwner = BuildConfig.GITHUB_UPDATE_OWNER.trim()
            .takeIf { it.isNotBlank() && !it.equals("REPLACE_WITH_GITHUB_OWNER", ignoreCase = true) }
            ?: UpdateRepoConfig.DEFAULT_OWNER
        val defaultRepo = BuildConfig.GITHUB_UPDATE_REPO.trim()
            .ifBlank { UpdateRepoConfig.DEFAULT_REPO_NAME }
        val defaultBranch = BuildConfig.GITHUB_UPDATE_BRANCH.trim()
            .ifBlank { UpdateRepoConfig.DEFAULT_BRANCH }
        UpdateRepoConfig(
            owner = prefs[KEY_GITHUB_OWNER]?.trim()?.takeIf {
                it.isNotBlank() && !it.equals("REPLACE_WITH_GITHUB_OWNER", ignoreCase = true)
            } ?: defaultOwner,
            repo = prefs[KEY_GITHUB_REPO]?.trim()?.ifBlank { defaultRepo } ?: defaultRepo,
            branch = prefs[KEY_GITHUB_BRANCH]?.trim()?.ifBlank { defaultBranch } ?: defaultBranch
        )
    }

    override val cacheRecordFlow: Flow<CachedUpdateRecord> = dataStore.data.map { prefs ->
        CachedUpdateRecord(
            manifestJson = prefs[KEY_CACHED_MANIFEST_JSON],
            etag = prefs[KEY_CACHED_ETAG],
            lastCheckedEpochMs = prefs[KEY_LAST_CHECKED_MS] ?: 0L,
            lastRepoSlug = prefs[KEY_LAST_REPO_SLUG],
            dismissedVersionCode = prefs[KEY_DISMISSED_VERSION] ?: 0,
            notifiedVersionCode = prefs[KEY_NOTIFIED_VERSION] ?: 0
        )
    }

    override suspend fun getRepoConfig(): UpdateRepoConfig = repoConfigFlow.first()

    override suspend fun setRepoConfig(owner: String, repo: String, branch: String) {
        val normalizedOwner = owner.trim()
        val normalizedRepo = repo.trim().ifBlank { UpdateRepoConfig.DEFAULT_REPO_NAME }
        val normalizedBranch = branch.trim().ifBlank { UpdateRepoConfig.DEFAULT_BRANCH }
        dataStore.edit { prefs ->
            prefs[KEY_GITHUB_OWNER] = normalizedOwner
            prefs[KEY_GITHUB_REPO] = normalizedRepo
            prefs[KEY_GITHUB_BRANCH] = normalizedBranch
            // Invalidate old ETag/manifest when switching repository coordinates
            prefs.remove(KEY_CACHED_ETAG)
            prefs.remove(KEY_CACHED_MANIFEST_JSON)
            prefs[KEY_LAST_CHECKED_MS] = 0L
        }
    }

    override suspend fun getCacheRecord(): CachedUpdateRecord = cacheRecordFlow.first()

    override suspend fun saveCachedManifest(
        manifestJson: String,
        etag: String?,
        checkedAtEpochMs: Long,
        repoSlug: String
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_CACHED_MANIFEST_JSON] = manifestJson
            if (etag != null) prefs[KEY_CACHED_ETAG] = etag else prefs.remove(KEY_CACHED_ETAG)
            prefs[KEY_LAST_CHECKED_MS] = checkedAtEpochMs
            prefs[KEY_LAST_REPO_SLUG] = repoSlug
        }
    }

    override suspend fun updateLastChecked(checkedAtEpochMs: Long, repoSlug: String) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_CHECKED_MS] = checkedAtEpochMs
            prefs[KEY_LAST_REPO_SLUG] = repoSlug
        }
    }

    override suspend fun setDismissedVersionCode(versionCode: Int) {
        dataStore.edit { it[KEY_DISMISSED_VERSION] = versionCode }
    }

    override suspend fun setNotifiedVersionCode(versionCode: Int) {
        dataStore.edit { it[KEY_NOTIFIED_VERSION] = versionCode }
    }

    private companion object {
        val KEY_GITHUB_OWNER = stringPreferencesKey("update_github_owner")
        val KEY_GITHUB_REPO = stringPreferencesKey("update_github_repo")
        val KEY_GITHUB_BRANCH = stringPreferencesKey("update_github_branch")
        val KEY_CACHED_MANIFEST_JSON = stringPreferencesKey("update_cached_manifest_json")
        val KEY_CACHED_ETAG = stringPreferencesKey("update_cached_etag")
        val KEY_LAST_CHECKED_MS = longPreferencesKey("update_last_checked_epoch_ms")
        val KEY_LAST_REPO_SLUG = stringPreferencesKey("update_last_repo_slug")
        val KEY_DISMISSED_VERSION = intPreferencesKey("update_dismissed_version_code")
        val KEY_NOTIFIED_VERSION = intPreferencesKey("update_notified_version_code")
    }
}

@Singleton
class VersionChecker @Inject constructor(
    private val fetcher: VersionManifestFetcher,
    private val cacheStore: UpdateCacheStore,
    private val buildInfo: AppBuildInfoProvider
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = false
    }

    suspend fun getCachedAvailability(nowEpochMs: Long = System.currentTimeMillis()): UpdateAvailability {
        val cache = cacheStore.getCacheRecord()
        val repoConfig = cacheStore.getRepoConfig()
        val cachedJson = cache.manifestJson ?: return UpdateAvailability.Idle
        val manifest = parseManifestOrNull(cachedJson) ?: return UpdateAvailability.Idle
        return evaluateManifest(
            manifest = manifest,
            repoConfig = repoConfig,
            checkedAtEpochMs = cache.lastCheckedEpochMs.takeIf { it > 0L } ?: nowEpochMs,
            fromCache = true
        )
    }

    suspend fun checkForUpdates(
        forceRefresh: Boolean = false,
        nowEpochMs: Long = System.currentTimeMillis(),
        cooldownMs: Long = DEFAULT_CHECK_COOLDOWN_MS
    ): UpdateAvailability {
        val repoConfig = cacheStore.getRepoConfig()
        val installedCode = buildInfo.installedVersionCode
        val installedName = buildInfo.installedVersionName

        if (!repoConfig.isConfigured) {
            return UpdateAvailability.Error(
                message = "GitHub repository is not configured. Expected ${UpdateRepoConfig.DEFAULT_OWNER}/${UpdateRepoConfig.DEFAULT_REPO_NAME} (${UpdateRepoConfig.DEFAULT_BRANCH} branch).",
                kind = UpdateErrorKind.REPO_NOT_CONFIGURED,
                installedVersionCode = installedCode,
                installedVersionName = installedName,
                checkedAtEpochMs = nowEpochMs
            )
        }

        val repoSlug = "${repoConfig.normalizedOwner}/${repoConfig.normalizedRepo}@${repoConfig.normalizedBranch}"
        val cache = cacheStore.getCacheRecord()
        val cachedManifest = cache.manifestJson?.let(::parseManifestOrNull)

        val withinCooldown = !forceRefresh &&
            cache.lastRepoSlug == repoSlug &&
            cache.lastCheckedEpochMs > 0L &&
            (nowEpochMs - cache.lastCheckedEpochMs) in 0 until cooldownMs &&
            cachedManifest != null

        if (withinCooldown) {
            return evaluateManifest(
                manifest = cachedManifest!!,
                repoConfig = repoConfig,
                checkedAtEpochMs = cache.lastCheckedEpochMs,
                fromCache = true
            )
        }

        val response = try {
            fetcher.fetchVersionJson(
                url = repoConfig.versionJsonRawUrl,
                etag = if (cache.lastRepoSlug == repoSlug) cache.etag else null
            )
        } catch (_: IOException) {
            if (!forceRefresh && cachedManifest != null && cachedManifest.versionCode > installedCode) {
                val cachedResult = evaluateManifest(
                    manifest = cachedManifest,
                    repoConfig = repoConfig,
                    checkedAtEpochMs = cache.lastCheckedEpochMs.takeIf { it > 0L } ?: nowEpochMs,
                    fromCache = true
                )
                if (cachedResult is UpdateAvailability.UpdateAvailable) {
                    return cachedResult
                }
            }
            return UpdateAvailability.Error(
                message = "Unable to reach GitHub Releases. Check your internet connection and retry.",
                kind = UpdateErrorKind.OFFLINE,
                installedVersionCode = installedCode,
                installedVersionName = installedName,
                checkedAtEpochMs = nowEpochMs
            )
        } catch (t: Throwable) {
            return UpdateAvailability.Error(
                message = t.message ?: "Unexpected network failure checking for updates.",
                kind = UpdateErrorKind.NETWORK_FAILURE,
                installedVersionCode = installedCode,
                installedVersionName = installedName,
                checkedAtEpochMs = nowEpochMs
            )
        }

        if (response.notModified && cachedManifest != null) {
            cacheStore.updateLastChecked(nowEpochMs, repoSlug)
            return evaluateManifest(
                manifest = cachedManifest,
                repoConfig = repoConfig,
                checkedAtEpochMs = nowEpochMs,
                fromCache = true
            )
        }

        when (response.statusCode) {
            403, 429 -> {
                return UpdateAvailability.Error(
                    message = "GitHub API or CDN rate limit reached. Cached check preserved; try again shortly.",
                    kind = UpdateErrorKind.RATE_LIMITED,
                    installedVersionCode = installedCode,
                    installedVersionName = installedName,
                    checkedAtEpochMs = nowEpochMs
                )
            }
            404 -> {
                return UpdateAvailability.Error(
                    message = "version.json was not found in ${repoConfig.normalizedOwner}/${repoConfig.normalizedRepo} (${repoConfig.normalizedBranch} branch). Ensure a release manifest is published.",
                    kind = UpdateErrorKind.MISSING_ASSET,
                    installedVersionCode = installedCode,
                    installedVersionName = installedName,
                    checkedAtEpochMs = nowEpochMs
                )
            }
            !in 200..299 -> {
                return UpdateAvailability.Error(
                    message = "GitHub returned HTTP ${response.statusCode} while checking for updates.",
                    kind = UpdateErrorKind.NETWORK_FAILURE,
                    installedVersionCode = installedCode,
                    installedVersionName = installedName,
                    checkedAtEpochMs = nowEpochMs
                )
            }
        }

        val rawJson = response.body
        val parsed = rawJson?.let(::parseManifestOrNull)
            ?: return UpdateAvailability.Error(
                message = "Invalid version.json format in ${repoSlug}.",
                kind = UpdateErrorKind.INVALID_MANIFEST,
                installedVersionCode = installedCode,
                installedVersionName = installedName,
                checkedAtEpochMs = nowEpochMs
            )

        // Optional size enrichment via GitHub Releases API when fileSizeBytes is missing
        val enrichedManifest = if (parsed.versionCode > installedCode && (parsed.fileSizeBytes == null || parsed.fileSizeBytes <= 0L)) {
            enrichWithReleaseAssetSize(parsed, repoConfig)
        } else {
            parsed
        }

        cacheStore.saveCachedManifest(
            manifestJson = json.encodeToString(enrichedManifest),
            etag = response.etag,
            checkedAtEpochMs = nowEpochMs,
            repoSlug = repoSlug
        )

        return evaluateManifest(
            manifest = enrichedManifest,
            repoConfig = repoConfig,
            checkedAtEpochMs = nowEpochMs,
            fromCache = false
        )
    }

    private suspend fun enrichWithReleaseAssetSize(
        manifest: RemoteVersionManifest,
        repoConfig: UpdateRepoConfig
    ): RemoteVersionManifest {
        val release = fetcher.fetchLatestReleaseMetadata(repoConfig.latestReleaseApiUrl) ?: return manifest
        if (release.draft) return manifest
        val matchedAsset = release.assets.firstOrNull { asset ->
            asset.browser_download_url == manifest.apkUrl ||
                (asset.name.endsWith(".apk", ignoreCase = true) && manifest.apkUrl.endsWith("/${asset.name}"))
        } ?: return manifest
        return manifest.copy(
            fileSizeBytes = matchedAsset.size.takeIf { it > 0L } ?: manifest.fileSizeBytes,
            releaseTag = release.tag_name.takeIf { it.isNotBlank() } ?: manifest.releaseTag
        )
    }

    private fun evaluateManifest(
        manifest: RemoteVersionManifest,
        repoConfig: UpdateRepoConfig,
        checkedAtEpochMs: Long,
        fromCache: Boolean
    ): UpdateAvailability {
        val installedCode = buildInfo.installedVersionCode
        val installedName = buildInfo.installedVersionName

        if (manifest.versionCode <= 0 || manifest.versionName.isBlank()) {
            return UpdateAvailability.Error(
                message = "Invalid release version metadata in version.json.",
                kind = UpdateErrorKind.INVALID_MANIFEST,
                installedVersionCode = installedCode,
                installedVersionName = installedName,
                checkedAtEpochMs = checkedAtEpochMs
            )
        }

        if (manifest.versionCode <= installedCode) {
            return UpdateAvailability.UpToDate(
                installedVersionCode = installedCode,
                installedVersionName = installedName,
                checkedAtEpochMs = checkedAtEpochMs
            )
        }

        if (manifest.apkUrl.isBlank() || manifest.apkUrl == "GITHUB_RELEASE_APK_URL") {
            return UpdateAvailability.Error(
                message = "Release v${manifest.versionName} is missing a published GitHub Release APK asset URL.",
                kind = UpdateErrorKind.MISSING_ASSET,
                installedVersionCode = installedCode,
                installedVersionName = installedName,
                checkedAtEpochMs = checkedAtEpochMs
            )
        }

        if (!isTrustedGitHubApkUrl(manifest.apkUrl, repoConfig)) {
            return UpdateAvailability.Error(
                message = "Refused untrusted or non-HTTPS APK URL in version.json.",
                kind = UpdateErrorKind.INVALID_URL,
                installedVersionCode = installedCode,
                installedVersionName = installedName,
                checkedAtEpochMs = checkedAtEpochMs
            )
        }

        if (!isValidSha256Hex(manifest.sha256)) {
            return UpdateAvailability.Error(
                message = "Release v${manifest.versionName} is missing a valid SHA-256 checksum.",
                kind = UpdateErrorKind.INVALID_MANIFEST,
                installedVersionCode = installedCode,
                installedVersionName = installedName,
                checkedAtEpochMs = checkedAtEpochMs
            )
        }

        val mandatoryBlocked = manifest.mandatory && installedCode < manifest.minSupportedVersion
        return UpdateAvailability.UpdateAvailable(
            manifest = manifest,
            installedVersionCode = installedCode,
            installedVersionName = installedName,
            isMandatoryBlocked = mandatoryBlocked,
            checkedAtEpochMs = checkedAtEpochMs,
            fromCache = fromCache
        )
    }

    private fun parseManifestOrNull(rawJson: String): RemoteVersionManifest? {
        return runCatching {
            json.decodeFromString<RemoteVersionManifest>(rawJson)
        }.getOrNull()
    }

    companion object {
        const val DEFAULT_CHECK_COOLDOWN_MS = 60L * 60L * 1000L

        private val SHA256_REGEX = Regex("^[a-fA-F0-9]{64}$")

        fun isValidSha256Hex(value: String): Boolean = SHA256_REGEX.matches(value.trim())

        fun isTrustedGitHubApkUrl(url: String, repoConfig: UpdateRepoConfig): Boolean {
            val trimmed = url.trim()
            if (!trimmed.startsWith("https://", ignoreCase = true)) return false
            val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            if (uri.userInfo != null) return false
            val host = uri.host?.lowercase() ?: return false
            val path = uri.path ?: return false

            return when (host) {
                "github.com" -> {
                    val expectedPrefix = "/${repoConfig.normalizedOwner}/${repoConfig.normalizedRepo}/releases/download/"
                    path.startsWith(expectedPrefix, ignoreCase = true) &&
                        path.endsWith(".apk", ignoreCase = true)
                }
                "objects.githubusercontent.com",
                "release-assets.githubusercontent.com",
                "github-releases.githubusercontent.com" -> true
                else -> false
            }
        }
    }
}

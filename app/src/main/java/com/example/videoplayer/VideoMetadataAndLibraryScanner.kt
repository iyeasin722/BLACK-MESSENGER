package com.example.videoplayer

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.example.core.data.local.BmVideoDao
import com.example.core.data.local.BmVideoFolderEntity
import com.example.core.data.local.BmVideoLibraryEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

data class VideoScanSummary(
    val scannedSafCount: Int = 0,
    val scannedOfflineCount: Int = 0,
    val scannedTdLibCacheCount: Int = 0,
    val scannedMediaStoreCount: Int = 0
)

/**
 * Google Play-compliant video library scanner:
 * 1) Persisted SAF folder grants (`OpenDocumentTree`)
 * 2) User-picked media URIs (`PickMultipleVisualMedia(VideoOnly)`)
 * 3) App-managed Offline Videos vault (`filesDir/offline_videos`)
 * 4) Authorized TDLib downloaded video cache (`tdlib_isolated` / `tdlib_accounts`)
 * 5) App-owned MediaStore video records without requesting broad storage permissions.
 */
@Singleton
class VideoMetadataAndLibraryScanner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val videoDao: BmVideoDao
) {
    val offlineVideosDir: File
        get() = File(context.filesDir, "offline_videos").apply { mkdirs() }

    private val thumbnailsDir: File
        get() = File(context.cacheDir, "video_thumbnails").apply { mkdirs() }

    suspend fun authorizeAndScanFolder(treeUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            runCatching {
                context.contentResolver.takePersistableUriPermission(treeUri, takeFlags)
            }
            val root = DocumentFile.fromTreeUri(context, treeUri)
                ?: throw IllegalStateException("Selected folder could not be accessed.")
            val folderName = root.name?.takeIf { it.isNotBlank() } ?: "Authorized Folder"
            videoDao.upsertAuthorizedFolder(
                BmVideoFolderEntity(
                    treeUri = treeUri.toString(),
                    displayName = folderName,
                    lastScannedEpochMs = System.currentTimeMillis()
                )
            )
            val entries = mutableListOf<BmVideoLibraryEntity>()
            collectSafTreeVideos(root, folderName, entries, maxDepth = 4)
            if (entries.isNotEmpty()) {
                videoDao.upsertLibraryVideos(entries)
            }
            entries.size
        }
    }

    suspend fun removeAuthorizedFolder(treeUri: String) = withContext(Dispatchers.IO) {
        runCatching {
            val parsed = Uri.parse(treeUri)
            context.contentResolver.releasePersistableUriPermission(
                parsed,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        videoDao.deleteAuthorizedFolder(treeUri)
    }

    suspend fun importPickedMediaUris(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext 0
        val imported = mutableListOf<BmVideoLibraryEntity>()
        for (uri in uris) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            extractUriEntity(
                uri = uri,
                sourceType = VideoSourceType.LOCAL_PICKED,
                folderName = "Picked Videos"
            )?.let { imported += it }
        }
        if (imported.isNotEmpty()) {
            videoDao.upsertLibraryVideos(imported)
        }
        imported.size
    }

    suspend fun refreshAuthorizedLibrary(): VideoScanSummary = withContext(Dispatchers.IO) {
        val safFolders = videoDao.getAuthorizedFoldersSnapshot()
        val safEntries = mutableListOf<BmVideoLibraryEntity>()
        val activeSafUris = mutableListOf<String>()

        for (folder in safFolders) {
            val root = DocumentFile.fromTreeUri(context, Uri.parse(folder.treeUri))
            if (root != null && root.exists() && root.canRead()) {
                collectSafTreeVideos(root, folder.displayName, safEntries, maxDepth = 4)
                videoDao.upsertAuthorizedFolder(folder.copy(lastScannedEpochMs = System.currentTimeMillis()))
            }
        }
        safEntries.forEach { activeSafUris += it.uriOrPath }
        if (activeSafUris.isNotEmpty()) {
            videoDao.pruneStaleSafVideos(activeSafUris)
            videoDao.upsertLibraryVideos(safEntries)
        } else if (safFolders.isEmpty()) {
            videoDao.deleteBySourceType(VideoSourceType.SAF_FOLDER.name)
        }

        val offlineEntries = scanDirectoryForVideos(
            rootDir = offlineVideosDir,
            sourceType = VideoSourceType.APP_OFFLINE,
            folderName = "Offline Videos",
            isOfflineSaved = true
        )
        videoDao.deleteBySourceType(VideoSourceType.APP_OFFLINE.name)
        if (offlineEntries.isNotEmpty()) {
            videoDao.upsertLibraryVideos(offlineEntries)
        }

        val tdLibEntries = scanTdLibVideoCache()
        videoDao.deleteBySourceType(VideoSourceType.TDLIB_CACHE.name)
        if (tdLibEntries.isNotEmpty()) {
            videoDao.upsertLibraryVideos(tdLibEntries)
        }

        val ownMediaStoreEntries = scanAppOwnedMediaStoreVideos()
        if (ownMediaStoreEntries.isNotEmpty()) {
            videoDao.upsertLibraryVideos(ownMediaStoreEntries)
        }

        VideoScanSummary(
            scannedSafCount = safEntries.size,
            scannedOfflineCount = offlineEntries.size,
            scannedTdLibCacheCount = tdLibEntries.size,
            scannedMediaStoreCount = ownMediaStoreEntries.size
        )
    }

    suspend fun saveCompletedFileForOffline(
        sourceFile: File,
        desiredFileName: String,
        mimeType: String,
        telegramChatId: Long?,
        telegramMessageId: Long?,
        telegramFileId: Int?,
        channelTitle: String?,
        isProtectedContent: Boolean
    ): Result<BlackVideoItem> = withContext(Dispatchers.IO) {
        if (isProtectedContent) {
            return@withContext Result.failure(
                SecurityException("Saving offline is blocked by Telegram protected content settings.")
            )
        }
        if (!sourceFile.exists() || sourceFile.length() <= 0L) {
            return@withContext Result.failure(IllegalStateException("Video download is not complete yet."))
        }
        runCatching {
            val safeName = desiredFileName.replace(Regex("[^a-zA-Z0-9._ -]"), "_").ifBlank {
                "tg_video_${telegramFileId ?: System.currentTimeMillis()}.mp4"
            }
            val destFile = File(offlineVideosDir, "${telegramChatId ?: 0}_${telegramMessageId ?: System.currentTimeMillis()}_$safeName")
            if (sourceFile.absolutePath != destFile.absolutePath) {
                sourceFile.copyTo(destFile, overwrite = true)
            }
            val meta = probeLocalFile(destFile)
            val key = "offline:${destFile.absolutePath}"
            val thumb = ensureThumbnailForFile(key, destFile)
            val entity = BmVideoLibraryEntity(
                videoKey = key,
                sourceType = VideoSourceType.APP_OFFLINE.name,
                title = safeName,
                folderName = "Offline Videos",
                uriOrPath = destFile.absolutePath,
                mimeType = meta.mimeType ?: mimeType.ifBlank { "video/mp4" },
                durationMs = meta.durationMs,
                width = meta.width,
                height = meta.height,
                sizeBytes = destFile.length(),
                thumbnailPath = thumb,
                telegramChatId = telegramChatId,
                telegramMessageId = telegramMessageId,
                telegramFileId = telegramFileId,
                telegramChannelTitle = channelTitle,
                supportsStreaming = false,
                isProtectedContent = false,
                isOfflineSaved = true,
                modifiedEpochMs = destFile.lastModified()
            )
            videoDao.upsertLibraryVideo(entity)
            entity.toDomain()
        }
    }

    suspend fun deleteOfflineOrLibraryVideo(item: BlackVideoItem): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (item.sourceType == VideoSourceType.APP_OFFLINE) {
                val file = File(item.uriOrPath)
                if (file.exists() && file.canonicalPath.startsWith(offlineVideosDir.canonicalPath)) {
                    file.delete()
                }
            }
            videoDao.deleteLibraryVideo(item.videoKey)
        }
    }

    private fun collectSafTreeVideos(
        node: DocumentFile,
        rootFolderName: String,
        out: MutableList<BmVideoLibraryEntity>,
        maxDepth: Int
    ) {
        if (maxDepth < 0 || !node.canRead()) return
        for (child in node.listFiles()) {
            if (child.isDirectory) {
                collectSafTreeVideos(child, child.name ?: rootFolderName, out, maxDepth - 1)
            } else if (child.isFile) {
                val mime = child.type.orEmpty()
                val name = child.name.orEmpty()
                if (mime.startsWith("video/") || hasVideoExtension(name)) {
                    extractUriEntity(
                        uri = child.uri,
                        sourceType = VideoSourceType.SAF_FOLDER,
                        folderName = rootFolderName,
                        fallbackName = name,
                        fallbackMime = mime,
                        fallbackSize = child.length(),
                        fallbackModified = child.lastModified()
                    )?.let { out += it }
                }
            }
        }
    }

    private fun extractUriEntity(
        uri: Uri,
        sourceType: VideoSourceType,
        folderName: String,
        fallbackName: String = "",
        fallbackMime: String = "",
        fallbackSize: Long = 0L,
        fallbackModified: Long = System.currentTimeMillis()
    ): BmVideoLibraryEntity? {
        val resolver = context.contentResolver
        var displayName = fallbackName
        var sizeBytes = fallbackSize
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = c.getString(nameIdx).orEmpty().ifBlank { displayName }
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) sizeBytes = c.getLong(sizeIdx)
                }
            }
        }
        val resolvedTitle = displayName.ifBlank { uri.lastPathSegment ?: "Video" }
        val mime = resolver.getType(uri) ?: fallbackMime.ifBlank { "video/mp4" }
        val meta = probeUri(uri)
        val key = "uri:$uri"
        val thumb = ensureThumbnailForUri(key, uri)
        return BmVideoLibraryEntity(
            videoKey = key,
            sourceType = sourceType.name,
            title = resolvedTitle,
            folderName = folderName,
            uriOrPath = uri.toString(),
            mimeType = meta.mimeType ?: mime,
            durationMs = meta.durationMs,
            width = meta.width,
            height = meta.height,
            sizeBytes = sizeBytes,
            thumbnailPath = thumb,
            modifiedEpochMs = fallbackModified
        )
    }

    private fun scanTdLibVideoCache(): List<BmVideoLibraryEntity> {
        val candidateDirs = listOf(
            File(context.filesDir, "tdlib_isolated"),
            File(context.filesDir, "tdlib_accounts")
        )
        val collected = mutableListOf<BmVideoLibraryEntity>()
        for (dir in candidateDirs) {
            if (dir.exists()) {
                collected += scanDirectoryForVideos(
                    rootDir = dir,
                    sourceType = VideoSourceType.TDLIB_CACHE,
                    folderName = "Telegram Cache",
                    isOfflineSaved = false
                )
            }
        }
        return collected
    }

    private fun scanDirectoryForVideos(
        rootDir: File,
        sourceType: VideoSourceType,
        folderName: String,
        isOfflineSaved: Boolean
    ): List<BmVideoLibraryEntity> {
        if (!rootDir.exists() || !rootDir.isDirectory) return emptyList()
        val list = mutableListOf<BmVideoLibraryEntity>()
        rootDir.walkTopDown()
            .maxDepth(5)
            .filter { it.isFile && it.length() > 0L && hasVideoExtension(it.name) }
            .forEach { file ->
                val meta = probeLocalFile(file)
                val key = if (isOfflineSaved) "offline:${file.absolutePath}" else "cache:${file.absolutePath}"
                val thumb = ensureThumbnailForFile(key, file)
                list += BmVideoLibraryEntity(
                    videoKey = key,
                    sourceType = sourceType.name,
                    title = file.name,
                    folderName = folderName,
                    uriOrPath = file.absolutePath,
                    mimeType = meta.mimeType ?: guessMimeFromName(file.name),
                    durationMs = meta.durationMs,
                    width = meta.width,
                    height = meta.height,
                    sizeBytes = file.length(),
                    thumbnailPath = thumb,
                    isOfflineSaved = isOfflineSaved,
                    modifiedEpochMs = file.lastModified()
                )
            }
        return list
    }

    private fun scanAppOwnedMediaStoreVideos(): List<BmVideoLibraryEntity> {
        val entries = mutableListOf<BmVideoLibraryEntity>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            return emptyList()
        }
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.OWNER_PACKAGE_NAME
        )
        val selection = "${MediaStore.Video.Media.OWNER_PACKAGE_NAME} = ?"
        val args = arrayOf(context.packageName)
        runCatching {
            context.contentResolver.query(collection, projection, selection, args, "${MediaStore.Video.Media.DATE_MODIFIED} DESC")?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val mimeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val wCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val hCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val modCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)

                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val contentUri = Uri.withAppendedPath(collection, id.toString())
                    val key = "mediastore:$id"
                    val thumb = ensureThumbnailForUri(key, contentUri)
                    entries += BmVideoLibraryEntity(
                        videoKey = key,
                        sourceType = VideoSourceType.APP_OFFLINE.name,
                        title = c.getString(nameCol) ?: "Saved Video #$id",
                        folderName = "Movies / BLACK MESSENGER",
                        uriOrPath = contentUri.toString(),
                        mimeType = c.getString(mimeCol) ?: "video/mp4",
                        durationMs = c.getLong(durCol).coerceAtLeast(0L),
                        width = c.getInt(wCol).coerceAtLeast(0),
                        height = c.getInt(hCol).coerceAtLeast(0),
                        sizeBytes = c.getLong(sizeCol).coerceAtLeast(0L),
                        thumbnailPath = thumb,
                        isOfflineSaved = true,
                        modifiedEpochMs = c.getLong(modCol) * 1000L
                    )
                }
            }
        }
        return entries
    }

    data class ProbedVideoMeta(
        val durationMs: Long = 0L,
        val width: Int = 0,
        val height: Int = 0,
        val mimeType: String? = null
    )

    fun probeLocalFile(file: File): ProbedVideoMeta {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(file.absolutePath)
            readMetadata(mmr)
        } catch (_: Throwable) {
            ProbedVideoMeta()
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun probeUri(uri: Uri): ProbedVideoMeta {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(context, uri)
            readMetadata(mmr)
        } catch (_: Throwable) {
            ProbedVideoMeta()
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun readMetadata(mmr: MediaMetadataRetriever): ProbedVideoMeta {
        val dur = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        val w = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        val h = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        val mime = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
        return ProbedVideoMeta(durationMs = dur, width = w, height = h, mimeType = mime)
    }

    private fun ensureThumbnailForFile(key: String, file: File): String? {
        val outFile = File(thumbnailsDir, "${sha1(key)}.jpg")
        if (outFile.exists() && outFile.length() > 0L) return outFile.absolutePath
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(file.absolutePath)
            val bmp = mmr.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: mmr.frameAtTime
            if (bmp != null) {
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 78, fos)
                }
                bmp.recycle()
                outFile.absolutePath
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun ensureThumbnailForUri(key: String, uri: Uri): String? {
        val outFile = File(thumbnailsDir, "${sha1(key)}.jpg")
        if (outFile.exists() && outFile.length() > 0L) return outFile.absolutePath
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(context, uri)
            val bmp = mmr.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: mmr.frameAtTime
            if (bmp != null) {
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 78, fos)
                }
                bmp.recycle()
                outFile.absolutePath
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun sha1(input: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun hasVideoExtension(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in setOf("mp4", "mkv", "webm", "mov", "3gp", "m4v", "ts", "avi")
    }

    private fun guessMimeFromName(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "mov" -> "video/quicktime"
        "3gp" -> "video/3gpp"
        "ts" -> "video/mp2t"
        else -> "video/mp4"
    }
}

internal fun BmVideoLibraryEntity.toDomain(): BlackVideoItem = BlackVideoItem(
    videoKey = videoKey,
    sourceType = runCatching { VideoSourceType.valueOf(sourceType) }.getOrDefault(VideoSourceType.LOCAL_PICKED),
    title = title,
    folderName = folderName,
    uriOrPath = uriOrPath,
    mimeType = mimeType,
    durationMs = durationMs,
    width = width,
    height = height,
    sizeBytes = sizeBytes,
    thumbnailPath = thumbnailPath,
    telegramChatId = telegramChatId,
    telegramMessageId = telegramMessageId,
    telegramFileId = telegramFileId,
    telegramChannelTitle = telegramChannelTitle,
    supportsStreaming = supportsStreaming,
    isProtectedContent = isProtectedContent,
    isOfflineSaved = isOfflineSaved,
    modifiedEpochMs = modifiedEpochMs
)

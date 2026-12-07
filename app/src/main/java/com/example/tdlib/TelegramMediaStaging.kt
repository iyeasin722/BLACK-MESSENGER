package com.example.tdlib

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.core.model.AttachmentKind
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.g000sha256.tdl.dto.FileType
import dev.g000sha256.tdl.dto.FileTypeAudio
import dev.g000sha256.tdl.dto.FileTypeDocument
import dev.g000sha256.tdl.dto.FileTypePhoto
import dev.g000sha256.tdl.dto.FileTypeVideo
import dev.g000sha256.tdl.dto.FormattedText
import dev.g000sha256.tdl.dto.InputAudio
import dev.g000sha256.tdl.dto.InputDocument
import dev.g000sha256.tdl.dto.InputFileLocal
import dev.g000sha256.tdl.dto.InputMessageAudio
import dev.g000sha256.tdl.dto.InputMessageContent
import dev.g000sha256.tdl.dto.InputMessageDocument
import dev.g000sha256.tdl.dto.InputMessagePhoto
import dev.g000sha256.tdl.dto.InputMessageVideo
import dev.g000sha256.tdl.dto.InputPhoto
import dev.g000sha256.tdl.dto.InputVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

data class StagedTdLibMedia(
    val localPath: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val kind: AttachmentKind,
    val tdFileType: FileType,
    val width: Int = 0,
    val height: Int = 0,
    val durationSec: Int = 0,
    val title: String = "",
    val performer: String = "",
    val isTemporaryCopy: Boolean = false
) {
    fun toInputMessageContent(caption: String = ""): InputMessageContent {
        val formattedCaption = if (caption.isBlank()) null else FormattedText(caption.trim(), emptyArray())
        val inputFile = InputFileLocal(localPath)
        return when (kind) {
            AttachmentKind.IMAGE -> InputMessagePhoto(
                photo = InputPhoto(
                    photo = inputFile,
                    thumbnail = null,
                    video = null,
                    addedStickerFileIds = intArrayOf(),
                    width = width.coerceAtLeast(0),
                    height = height.coerceAtLeast(0)
                ),
                caption = formattedCaption,
                showCaptionAboveMedia = false,
                selfDestructType = null,
                hasSpoiler = false
            )

            AttachmentKind.VIDEO -> InputMessageVideo(
                video = InputVideo(
                    video = inputFile,
                    thumbnail = null,
                    cover = null,
                    startTimestamp = 0,
                    addedStickerFileIds = intArrayOf(),
                    duration = durationSec.coerceAtLeast(0),
                    width = width.coerceAtLeast(0),
                    height = height.coerceAtLeast(0),
                    supportsStreaming = true
                ),
                caption = formattedCaption,
                showCaptionAboveMedia = false,
                selfDestructType = null,
                hasSpoiler = false
            )

            AttachmentKind.AUDIO, AttachmentKind.VOICE -> InputMessageAudio(
                audio = InputAudio(
                    audio = inputFile,
                    albumCoverThumbnail = null,
                    duration = durationSec.coerceAtLeast(0),
                    title = title.ifBlank { fileName.substringBeforeLast('.') },
                    performer = performer
                ),
                caption = formattedCaption
            )

            AttachmentKind.DOCUMENT -> InputMessageDocument(
                document = InputDocument(
                    document = inputFile,
                    thumbnail = null,
                    disableContentTypeDetection = false
                ),
                caption = formattedCaption
            )
        }
    }
}

interface TelegramMediaStaging {
    suspend fun prepareMediaForTdLib(uri: Uri, stagingDir: File): StagedTdLibMedia
    fun cleanupStagedFile(path: String?, stagingDir: File)
}

@Singleton
class AndroidTelegramMediaStaging @Inject constructor(
    @ApplicationContext private val context: Context
) : TelegramMediaStaging {

    override suspend fun prepareMediaForTdLib(uri: Uri, stagingDir: File): StagedTdLibMedia =
        withContext(Dispatchers.IO) {
            stagingDir.mkdirs()

            // Avoid unnecessary file copies if URI already points to a readable local file path.
            if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                val directFile = File(uri.path!!)
                if (directFile.exists() && directFile.canRead()) {
                    val mime = guessMimeFromExtension(directFile.name)
                    val kind = classifyKind(mime, directFile.name)
                    val meta = probeMediaMetadata(directFile.absolutePath, kind)
                    val isInStagingDir = runCatching {
                        directFile.parentFile?.canonicalPath == stagingDir.canonicalPath
                    }.getOrDefault(false)
                    return@withContext StagedTdLibMedia(
                        localPath = directFile.absolutePath,
                        fileName = directFile.name,
                        mimeType = mime,
                        sizeBytes = directFile.length(),
                        kind = kind,
                        tdFileType = tdFileTypeFor(kind),
                        width = meta.width,
                        height = meta.height,
                        durationSec = meta.durationSec,
                        title = meta.title,
                        performer = meta.performer,
                        isTemporaryCopy = isInStagingDir
                    )
                }
            }

            val (displayName, queriedSize) = queryUriMeta(uri)
            val mimeType = context.contentResolver.getType(uri) ?: guessMimeFromExtension(displayName)
            val kind = classifyKind(mimeType, displayName)

            val sanitized = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)
            val stagedFile = File(stagingDir, "${System.currentTimeMillis()}_$sanitized")

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(stagedFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            } ?: throw IllegalStateException("Unable to open selected file stream for TDLib upload.")

            val finalSize = if (stagedFile.length() > 0L) stagedFile.length() else queriedSize
            val meta = probeMediaMetadata(stagedFile.absolutePath, kind)

            StagedTdLibMedia(
                localPath = stagedFile.absolutePath,
                fileName = displayName,
                mimeType = mimeType,
                sizeBytes = finalSize,
                kind = kind,
                tdFileType = tdFileTypeFor(kind),
                width = meta.width,
                height = meta.height,
                durationSec = meta.durationSec,
                title = meta.title,
                performer = meta.performer,
                isTemporaryCopy = true
            )
        }

    override fun cleanupStagedFile(path: String?, stagingDir: File) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists() && file.parentFile?.canonicalPath == stagingDir.canonicalPath) {
                file.delete()
            }
        }
    }

    private fun queryUriMeta(uri: Uri): Pair<String, Long> {
        var name = "telegram_media_${System.currentTimeMillis()}"
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                    if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
                }
            }
        }
        return name to size
    }

    private data class MediaProbe(
        val width: Int = 0,
        val height: Int = 0,
        val durationSec: Int = 0,
        val title: String = "",
        val performer: String = ""
    )

    private fun probeMediaMetadata(path: String, kind: AttachmentKind): MediaProbe {
        return when (kind) {
            AttachmentKind.IMAGE -> {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, opts)
                MediaProbe(width = opts.outWidth.coerceAtLeast(0), height = opts.outHeight.coerceAtLeast(0))
            }
            AttachmentKind.VIDEO, AttachmentKind.AUDIO, AttachmentKind.VOICE -> {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(path)
                    val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty()
                    val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty()
                    MediaProbe(
                        width = w,
                        height = h,
                        durationSec = (durMs / 1000L).toInt(),
                        title = title,
                        performer = artist
                    )
                } catch (_: Throwable) {
                    MediaProbe()
                } finally {
                    runCatching { retriever.release() }
                }
            }
            AttachmentKind.DOCUMENT -> MediaProbe()
        }
    }

    private fun classifyKind(mime: String, fileName: String): AttachmentKind {
        val lowerMime = mime.lowercase()
        val lowerName = fileName.lowercase()
        return when {
            lowerMime.startsWith("image/") || lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") ||
                lowerName.endsWith(".png") || lowerName.endsWith(".webp") -> AttachmentKind.IMAGE
            lowerMime.startsWith("video/") || lowerName.endsWith(".mp4") || lowerName.endsWith(".mkv") ||
                lowerName.endsWith(".mov") -> AttachmentKind.VIDEO
            lowerMime.startsWith("audio/") || lowerName.endsWith(".mp3") || lowerName.endsWith(".m4a") ||
                lowerName.endsWith(".ogg") || lowerName.endsWith(".wav") -> AttachmentKind.AUDIO
            else -> AttachmentKind.DOCUMENT
        }
    }

    private fun tdFileTypeFor(kind: AttachmentKind): FileType = when (kind) {
        AttachmentKind.IMAGE -> FileTypePhoto()
        AttachmentKind.VIDEO -> FileTypeVideo()
        AttachmentKind.AUDIO, AttachmentKind.VOICE -> FileTypeAudio()
        AttachmentKind.DOCUMENT -> FileTypeDocument()
    }

    private fun guessMimeFromExtension(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "mp4" -> "video/mp4"
        "mov" -> "video/quicktime"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "ogg" -> "audio/ogg"
        "pdf" -> "application/pdf"
        else -> "application/octet-stream"
    }
}

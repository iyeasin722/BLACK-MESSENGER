package com.example.videoplayer

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import kotlinx.coroutines.runBlocking
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import kotlin.math.min

data class TdLibFileStreamStatus(
    val fileId: Int,
    val localPath: String?,
    val expectedSizeBytes: Long,
    val downloadedSizeBytes: Long,
    val downloadOffsetBytes: Long,
    val downloadedPrefixBytes: Long,
    val isDownloadingActive: Boolean,
    val isDownloadingCompleted: Boolean,
    val errorMessage: String? = null
)

interface TdLibStreamBridge {
    suspend fun ensureDownloadAt(
        fileId: Int,
        offset: Long,
        priority: Int = 32
    ): TdLibFileStreamStatus?

    fun snapshotFileStatus(fileId: Int): TdLibFileStreamStatus?
}

object NoOpTdLibStreamBridge : TdLibStreamBridge {
    override suspend fun ensureDownloadAt(fileId: Int, offset: Long, priority: Int): TdLibFileStreamStatus? = null
    override fun snapshotFileStatus(fileId: Int): TdLibFileStreamStatus? = null
}

/**
 * Media3 DataSource supporting progressive playback while TDLib downloads `tdlib://file/<fileId>`
 * chunks on demand (`offset`, `downloadedPrefixSize`) alongside completed local file reads.
 */
@UnstableApi
class TdLibVideoDataSource(
    private val streamBridge: TdLibStreamBridge
) : BaseDataSource(/* isNetwork = */ true) {

    class Factory(
        private val streamBridge: TdLibStreamBridge
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = TdLibVideoDataSource(streamBridge)
    }

    private var currentUri: Uri? = null
    private var fileId: Int = -1
    private var supportsStreaming: Boolean = true
    private var totalLength: Long = C.LENGTH_UNSET.toLong()
    private var bytesRemaining: Long = 0L
    private var readPosition: Long = 0L
    private var randomAccessFile: RandomAccessFile? = null
    private var openedPath: String? = null
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        currentUri = dataSpec.uri
        val parsedId = parseFileId(dataSpec.uri)
        if (parsedId <= 0) {
            throw IOException("Invalid TDLib video URI: ${dataSpec.uri}")
        }
        fileId = parsedId
        supportsStreaming = dataSpec.uri.getQueryParameter("streaming")?.toBooleanStrictOrNull() ?: true
        readPosition = dataSpec.position

        val queryExpectedSize = dataSpec.uri.getQueryParameter("size")?.toLongOrNull() ?: 0L
        val requestedOffset = if (supportsStreaming) readPosition else 0L
        val initialStatus = runBlocking {
            streamBridge.ensureDownloadAt(fileId = fileId, offset = requestedOffset, priority = 32)
        } ?: throw DataSourceException(
            IllegalStateException("Telegram TDLib stream unavailable for file #$fileId."),
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED
        )

        val resolvedTotal = maxOf(initialStatus.expectedSizeBytes, queryExpectedSize)
        totalLength = if (resolvedTotal > 0L) resolvedTotal else C.LENGTH_UNSET.toLong()
        if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            bytesRemaining = dataSpec.length
        } else if (totalLength != C.LENGTH_UNSET.toLong()) {
            bytesRemaining = (totalLength - readPosition).coerceAtLeast(0L)
        } else {
            bytesRemaining = C.LENGTH_UNSET.toLong()
        }

        opened = true
        transferStarted(dataSpec)
        return bytesRemaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        val maxReadable = if (bytesRemaining == C.LENGTH_UNSET.toLong()) {
            length
        } else {
            min(length.toLong(), bytesRemaining).toInt()
        }
        if (maxReadable <= 0) return C.RESULT_END_OF_INPUT

        val availableBytes = waitForAvailableRange(readPosition)
        if (availableBytes <= 0L) {
            return C.RESULT_END_OF_INPUT
        }

        val raf = ensureRandomAccessFile()
            ?: throw IOException("TDLib downloaded file handle not ready for #$fileId")
        raf.seek(readPosition)
        val chunkLimit = min(maxReadable.toLong(), availableBytes).toInt().coerceAtLeast(1)
        val readCount = raf.read(buffer, offset, chunkLimit)
        if (readCount < 0) {
            if (bytesRemaining != C.LENGTH_UNSET.toLong()) {
                throw EOFException("Unexpected EOF reading TDLib video file #$fileId at $readPosition")
            }
            return C.RESULT_END_OF_INPUT
        }

        readPosition += readCount
        if (bytesRemaining != C.LENGTH_UNSET.toLong()) {
            bytesRemaining = (bytesRemaining - readCount).coerceAtLeast(0L)
        }
        bytesTransferred(readCount)
        return readCount
    }

    override fun getUri(): Uri? = currentUri

    override fun close() {
        currentUri = null
        try {
            randomAccessFile?.close()
        } finally {
            randomAccessFile = null
            openedPath = null
            if (opened) {
                opened = false
                transferEnded()
            }
        }
    }

    private fun ensureRandomAccessFile(): RandomAccessFile? {
        val status = streamBridge.snapshotFileStatus(fileId)
        val path = status?.localPath?.takeIf { it.isNotBlank() } ?: return randomAccessFile
        if (randomAccessFile != null && openedPath == path) {
            return randomAccessFile
        }
        val file = File(path)
        if (!file.exists()) return null
        randomAccessFile?.close()
        openedPath = path
        randomAccessFile = RandomAccessFile(file, "r")
        return randomAccessFile
    }

    private fun waitForAvailableRange(targetPos: Long): Long {
        var retriggeredSeek = false
        val deadlineMs = System.currentTimeMillis() + 30_000L
        while (System.currentTimeMillis() < deadlineMs) {
            val status = streamBridge.snapshotFileStatus(fileId)
            val err = status?.errorMessage
            if (!err.isNullOrBlank()) {
                throw IOException(err)
            }

            if (status != null && !status.localPath.isNullOrBlank()) {
                val diskFile = File(status.localPath)
                if (status.isDownloadingCompleted && diskFile.exists()) {
                    val avail = (diskFile.length() - targetPos).coerceAtLeast(0L)
                    if (avail > 0L) return avail
                    return 0L
                }

                val prefixStart = status.downloadOffsetBytes
                val prefixEnd = prefixStart + status.downloadedPrefixBytes
                if (targetPos in prefixStart until prefixEnd && diskFile.exists() && diskFile.length() > targetPos) {
                    val contiguous = min(prefixEnd, diskFile.length()) - targetPos
                    if (contiguous > 0L) return contiguous
                }
            }

            if (!retriggeredSeek) {
                retriggeredSeek = true
                val nextReqOffset = if (supportsStreaming) targetPos else 0L
                runBlocking {
                    streamBridge.ensureDownloadAt(fileId = fileId, offset = nextReqOffset, priority = 32)
                }
            }
            Thread.sleep(60L)
        }
        throw IOException("Timed out waiting for Telegram TDLib video stream at offset $targetPos")
    }

    companion object {
        const val SCHEME = "tdlib"

        fun buildUri(fileId: Int, expectedSizeBytes: Long, supportsStreaming: Boolean): Uri =
            Uri.Builder()
                .scheme(SCHEME)
                .authority("file")
                .appendPath(fileId.toString())
                .appendQueryParameter("size", expectedSizeBytes.coerceAtLeast(0L).toString())
                .appendQueryParameter("streaming", supportsStreaming.toString())
                .build()

        fun parseFileId(uri: Uri?): Int {
            if (uri == null || uri.scheme != SCHEME) return -1
            return uri.lastPathSegment?.toIntOrNull() ?: -1
        }
    }
}

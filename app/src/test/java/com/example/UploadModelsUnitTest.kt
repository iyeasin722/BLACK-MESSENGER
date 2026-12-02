package com.example

import com.example.upload.UploadPipeline
import com.example.upload.UploadState
import com.example.upload.UploadTaskUi
import org.junit.Assert.assertEquals
import org.junit.Test

class UploadModelsUnitTest {

    @Test
    fun `formats KB and MB speed and ETA accurately`() {
        val kbTask = UploadTaskUi(
            id = "1",
            pipeline = UploadPipeline.BLACK_MULTIPART,
            targetChatId = "c1",
            fileUri = "content://test/1",
            fileName = "doc.pdf",
            mimeType = "application/pdf",
            totalBytes = 1024 * 1024L,
            uploadedBytes = 512 * 1024L,
            speedBytesPerSec = 256.0 * 1024.0,
            etaSeconds = 75L,
            state = UploadState.UPLOADING,
            attemptCount = 1,
            isDryRun = false,
            errorMessage = null
        )
        assertEquals(50, kbTask.progressPercent)
        assertEquals("256.0 KB/s", kbTask.formattedSpeed())
        assertEquals("1m 15s", kbTask.formattedEta())

        val mbTask = kbTask.copy(speedBytesPerSec = 2.5 * 1024.0 * 1024.0)
        assertEquals("2.50 MB/s", mbTask.formattedSpeed())
    }
}

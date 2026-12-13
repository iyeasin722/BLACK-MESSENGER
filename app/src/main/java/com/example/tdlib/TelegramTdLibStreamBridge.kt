package com.example.tdlib

import com.example.videoplayer.TdLibFileStreamStatus
import com.example.videoplayer.TdLibStreamBridge
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TelegramTdLibStreamBridge @Inject constructor(
    private val telegramRepository: TelegramRepository
) : TdLibStreamBridge {
    override suspend fun ensureDownloadAt(
        fileId: Int,
        offset: Long,
        priority: Int
    ): TdLibFileStreamStatus? = telegramRepository.ensureFileDownloadAt(
        fileId = fileId,
        offset = offset,
        priority = priority
    )

    override fun snapshotFileStatus(fileId: Int): TdLibFileStreamStatus? =
        telegramRepository.snapshotLatestFile(fileId)
}

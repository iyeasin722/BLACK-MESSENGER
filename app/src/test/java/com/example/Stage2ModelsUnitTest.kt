package com.example

import com.example.core.model.AttachmentKind
import com.example.core.model.SystemMode
import com.example.ui.chatdetail.ChatDetailViewModel
import com.example.ui.chats.ChatListViewModel
import com.example.ui.contacts.ContactsViewModel
import com.example.ui.home.HomeViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage2ModelsUnitTest {

    @Test
    fun `demo chats and contacts are explicitly marked as preview data and isolated per mode`() {
        val homeDemos = HomeViewModel.demoRecentChats()
        assertTrue(homeDemos.isNotEmpty())
        assertTrue(homeDemos.all { it.isPreviewData })

        val tgDemos = ChatListViewModel.sampleDemoChats(SystemMode.TELEGRAM)
        val blkDemos = ChatListViewModel.sampleDemoChats(SystemMode.BLACK)
        assertTrue(tgDemos.all { it.mode == SystemMode.TELEGRAM && it.isPreviewData })
        assertTrue(blkDemos.all { it.mode == SystemMode.BLACK && it.isPreviewData })

        val contactDemos = ContactsViewModel.sampleDemoContacts()
        assertTrue(contactDemos.all { it.isPreviewData && !it.isDeviceContact })
    }

    @Test
    fun `demo chat detail thread includes image video voice audio and document previews`() {
        val messages = ChatDetailViewModel.buildDemoMessages(SystemMode.BLACK, "demo_blk_1")
        val kinds = messages.mapNotNull { it.attachmentKind }.toSet()
        assertEquals(
            setOf(
                AttachmentKind.IMAGE,
                AttachmentKind.VIDEO,
                AttachmentKind.VOICE,
                AttachmentKind.DOCUMENT,
                AttachmentKind.AUDIO
            ),
            kinds
        )
        assertTrue(messages.any { it.replyToSender != null && it.replyToSnippet != null })
        assertTrue(messages.all { it.isPreviewData })
    }
}

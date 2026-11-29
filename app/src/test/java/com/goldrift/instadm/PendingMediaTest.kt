package com.goldrift.instadm

import com.goldrift.instadm.data.OfflineThreadingIds
import com.goldrift.instadm.data.RecordedVoice
import com.goldrift.instadm.data.ReplySnapshot
import com.goldrift.instadm.data.pendingVoiceMessage
import com.goldrift.instadm.data.voiceOutboxPayload
import com.goldrift.instadm.ui.chat.ChatMessage
import com.goldrift.instadm.ui.chat.MessageSender
import com.goldrift.instadm.ui.chat.PendingMedia
import com.goldrift.instadm.ui.chat.toPreview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PendingMediaTest {
    @Test
    fun localMediaDrivesTheInboxPreview() {
        val message = ChatMessage(
            id = "local-1",
            text = "",
            sender = MessageSender.Me,
            timestamp = "12:00 PM",
            pending = true,
            localMedia = PendingMedia(
                uri = "content://capture/1",
                kind = "image",
                fileName = "capture.jpg",
            ),
        )

        val preview = message.toPreview()

        assertEquals("image", preview.kind)
        assertTrue(preview.fromViewer)
    }

    @Test
    fun localMediaClampsExtremeAspectRatios() {
        val tall = PendingMedia(uri = "u", kind = "image", fileName = "a", width = 100, height = 1000)
        val square = PendingMedia(uri = "u", kind = "image", fileName = "a")

        assertEquals(0.6f, tall.aspectRatio)
        assertEquals(1f, square.aspectRatio)
    }

    @Test
    fun offlineThreadingIdsAreUniqueAndNumeric() {
        val first = OfflineThreadingIds.next()
        val second = OfflineThreadingIds.next()

        assertNotEquals(first, second)
        assertTrue(first.all(Char::isDigit))
        assertTrue(second.toLong() > 0)
    }

    @Test
    fun voiceNoteOutboxEntryCarriesReplySnapshotAndReplyTo() {
        val reply = ReplySnapshot(
            id = "mid.orig",
            text = "tell me what happened",
            senderName = "Maya",
            isFromViewer = false,
            kind = "text",
            mediaCount = 0,
        )
        val recording = RecordedVoice(
            file = File("/tmp/voice.m4a"),
            fileName = "voice.m4a",
            mimeType = "audio/mp4",
            durationMs = 2_400,
            waveform = listOf(0.2f, 0.8f),
        )

        val entity = pendingVoiceMessage(
            localId = "local:voice-1",
            threadId = "thread-1",
            timestampMs = 1_800_000_000_000L,
            otid = "otid-voice-1",
            reply = reply,
        )
        val payload = voiceOutboxPayload(
            filePath = "/app/outbox/otid-voice-1.m4a",
            recording = recording,
            waveform = "[0.2,0.8]",
            reply = reply,
        )

        assertEquals("audio", entity.kind)
        assertEquals("mid.orig", entity.replyToId)
        assertEquals("tell me what happened", entity.replyToText)
        assertEquals("Maya", entity.replyToSender)
        assertFalse(entity.replyToIsFromViewer)
        assertEquals("text", entity.replyToKind)
        assertEquals(0, entity.replyToMediaCount)

        assertTrue(payload.getBoolean("voice"))
        assertEquals("[0.2,0.8]", payload.getString("waveform"))
        assertEquals("mid.orig", payload.getString("reply_to"))

        val withoutReply = voiceOutboxPayload(
            filePath = "/app/outbox/otid-voice-2.m4a",
            recording = recording,
            waveform = "[0.2,0.8]",
            reply = null,
        )
        assertFalse(withoutReply.has("reply_to"))
    }
}

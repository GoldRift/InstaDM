package com.goldrift.instadm

import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.goldrift.instadm.data.ChatStore
import com.goldrift.instadm.data.MediaReader
import com.goldrift.instadm.data.Outbox
import com.goldrift.instadm.data.OutboxSender
import com.goldrift.instadm.data.PickedMedia
import com.goldrift.instadm.data.RecordedVoice
import com.goldrift.instadm.data.ReplySnapshot
import com.goldrift.instadm.data.db.InstaDmDatabase
import com.goldrift.instadm.data.db.MessageStatus
import com.goldrift.instadm.data.db.OutboxState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class OutboxTest {
    private lateinit var db: InstaDmDatabase
    private lateinit var store: ChatStore
    private lateinit var scope: CoroutineScope
    private lateinit var outbox: Outbox
    private lateinit var dir: File
    private lateinit var sender: FakeSender

    private val now = 1_800_000_000_000L

    @Before
    fun setUp() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, InstaDmDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        store = ChatStore(db) { now }
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        sender = FakeSender()
        dir = File(context.cacheDir, "outbox-test-${UUID.randomUUID()}")
        outbox = Outbox(
            db = db,
            chatStore = store,
            sender = sender,
            mediaReader = MediaReader(context),
            outboxDir = dir,
            mediaCacheDir = dir,
            scope = scope,
            clock = { now },
            retryBackoffMs = 10,
        )
        store.ingestMailbox(JSONObject(MAILBOX))
    }

    @After
    fun tearDown() {
        scope.cancel()
        dir.deleteRecursively()
        db.close()
    }

    @Test
    fun queuedTextIsShownPendingThenReplacedByTheServerMessage() = runBlocking {
        val localId = outbox.enqueueText("thread-1", "hello")

        val pending = store.observeThread("thread-1").first().single()
        assertEquals(localId, pending.message.id)
        assertEquals(MessageStatus.PENDING, pending.message.status)
        assertEquals("hello", pending.message.text)
        assertEquals("hello", db.threads().thread("thread-1")!!.lastMessageText)

        val pendingEntry = db.outbox().nextPending()
        assertTrue("outbox row missing after enqueue", pendingEntry != null)
        outbox.drain()

        assertEquals("send was not called", 1, sender.textCalls)
        assertTrue("outbox row was not cleared", db.outbox().nextPending() == null)
        val remote = db.messages().message("mid.1")
        val local = db.messages().message(localId)
        assertTrue("remote=$remote local=$local", remote != null)
        val after = store.observeThread("thread-1").first()
        assertEquals("mid.1", after.single().message.id)
        assertEquals(MessageStatus.SENT, after.single().message.status)
        assertEquals("hello", after.single().message.text)
        assertEquals("mid.1", db.threads().thread("thread-1")!!.lastMessageId)
        assertEquals(1, sender.textCalls)
        assertTrue(db.outbox().nextPending() == null)
    }

    @Test
    fun failedSendStaysFailedAndRetryUsesTheSameOtid() = runBlocking {
        sender.failuresLeft = 10
        val localId = outbox.enqueueText("thread-1", "eventually sent")
        outbox.drain()

        val failed = withTimeout(5_000) {
            store.observeThread("thread-1").first { rows ->
                rows.singleOrNull()?.message?.status == MessageStatus.FAILED
            }
        }
        assertEquals(localId, failed.single().message.id)

        val entry = db.outbox().byLocalMessage(localId)!!
        assertEquals(3, entry.attempts)
        val otid = entry.otid

        sender.failuresLeft = 0
        outbox.retry(localId)
        val pendingEntry = db.outbox().nextPending()
        assertTrue("outbox row missing after enqueue", pendingEntry != null)
        outbox.drain()

        assertEquals("send was not called", 1, sender.textCalls)
        assertTrue("outbox row was not cleared", db.outbox().nextPending() == null)
        val remote = db.messages().message("mid.1")
        val local = db.messages().message(localId)
        assertTrue("remote=$remote local=$local", remote != null)
        val after = store.observeThread("thread-1").first()
        assertEquals("mid.1", after.single().message.id)
        assertEquals(MessageStatus.SENT, after.single().message.status)
        assertEquals(otid, sender.lastOtid)
    }

    @Test
    fun queuedVoiceNoteIsPlayableBeforeUpload() = runBlocking {
        val recording = File(dir.apply { mkdirs() }, "voice.m4a").apply {
            writeBytes(ByteArray(1024) { 1 })
        }
        val localId = outbox.enqueueVoiceNote(
            "thread-1",
            RecordedVoice(
                file = recording,
                fileName = "voice.m4a",
                mimeType = "audio/mp4",
                durationMs = 1_500,
                waveform = listOf(0.2f, 0.6f),
            ),
        )

        val pending = store.observeThread("thread-1").first().single()
        assertEquals(localId, pending.message.id)
        assertEquals("audio", pending.message.kind)
        val attachment = pending.attachments.single()
        assertEquals("audio", attachment.kind)
        assertEquals(1_500L, attachment.durationMs)
        assertEquals("audio/mp4", attachment.mimeType)
        assertEquals("[0.2,0.6]", attachment.waveform)
        assertTrue(File(attachment.localPath).isFile)
        assertTrue(File(attachment.localPath).length() > 0)

        val entry = db.outbox().byLocalMessage(localId)!!
        val payload = JSONObject(entry.payloadJson)
        assertTrue(payload.optBoolean("voice"))
        assertEquals("[0.2,0.6]", payload.optString("waveform"))

        // The fake sender rejects media, so the queue settles as failed while
        // keeping the same payload for a retry.
        outbox.drain()
        val failed = withTimeout(5_000) {
            store.observeThread("thread-1").first { rows ->
                rows.singleOrNull()?.message?.status == MessageStatus.FAILED
            }
        }
        assertEquals("audio", failed.single().message.kind)
    }

    @Test
    fun interruptedSendIsRetriedAfterRestart() = runBlocking {
        val localId = outbox.enqueueText("thread-1", "after crash")
        val entry = db.outbox().byLocalMessage(localId)!!
        db.outbox().updateState(entry.id, OutboxState.SENDING, 0, "", now)

        outbox.start()
        delay(500)

        assertEquals("send was not called", 1, sender.textCalls)
        val remote = db.messages().message("mid.1")
        val local = db.messages().message(localId)
        assertTrue("remote=$remote local=$local", remote != null)
        val rows = store.observeThread("thread-1").first()
        assertEquals("rows=${rows.map { it.message.id }}", "mid.1", rows.single().message.id)
        assertEquals(1, sender.textCalls)
    }

    @Test
    fun enqueueShareQueuesMediaAndTextAcrossMultipleThreadsIndependently() = runBlocking {
        val source = File(dir.apply { mkdirs() }, "source.jpg").apply {
            writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte()))
        }
        val picked = PickedMedia(
            uri = Uri.fromFile(source),
            fileName = "photo.jpg",
            mimeType = "image/jpeg",
            sizeBytes = source.length(),
            width = 10,
            height = 10,
        )

        val result = outbox.enqueueShare(
            threadIds = listOf("thread-1", "thread-2"),
            text = "check this out",
            media = listOf(picked),
        )

        assertEquals(listOf("thread-1", "thread-2"), result.queuedThreadIds)
        assertEquals(0, result.failedMediaCount)

        val pending1 = store.observeThread("thread-1").first()
        val pending2 = store.observeThread("thread-2").first()
        assertEquals(2, pending1.size)
        assertEquals(2, pending2.size)
        assertEquals(listOf("image", "text"), pending1.map { it.message.kind })
        assertEquals(listOf("image", "text"), pending2.map { it.message.kind })
        assertTrue(pending1.all { it.message.status == MessageStatus.PENDING })
        assertTrue(pending2.all { it.message.status == MessageStatus.PENDING })
        assertEquals("check this out", pending1[1].message.text)
        assertEquals("check this out", pending2[1].message.text)

        val localIds = (pending1 + pending2).map { it.message.id }
        assertEquals(4, localIds.toSet().size)
        val otids = (pending1 + pending2).map { it.message.otid }
        assertEquals(4, otids.toSet().size)

        val path1 = pending1[0].attachments.single().localPath
        val path2 = pending2[0].attachments.single().localPath
        assertTrue(path1.isNotBlank() && path2.isNotBlank() && path1 != path2)
        assertTrue(File(path1).isFile)
        assertTrue(File(path2).isFile)

        sender.allowMedia = true
        outbox.drain()

        assertEquals(listOf("thread-1", "thread-2"), sender.mediaCalls.map { it.first })
        assertEquals(2, sender.textCalls)
        assertTrue(db.outbox().nextPending() == null)

        val sent1 = store.observeThread("thread-1").first()
        val sent2 = store.observeThread("thread-2").first()
        assertEquals(2, sent1.size)
        assertEquals(2, sent2.size)
        assertTrue(sent1.all { it.message.status == MessageStatus.SENT })
        assertTrue(sent2.all { it.message.status == MessageStatus.SENT })
    }

    @Test
    fun queuedMediaReplyKeepsReplySnapshotAndSendsReplyTo() = runBlocking {
        val source = File(dir.apply { mkdirs() }, "reply.jpg").apply {
            writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte()))
        }
        val picked = PickedMedia(
            uri = Uri.fromFile(source),
            fileName = "reply.jpg",
            mimeType = "image/jpeg",
            sizeBytes = source.length(),
            width = 10,
            height = 10,
        )
        val reply = ReplySnapshot(
            id = "message-1",
            text = "send me a picture",
            senderName = "Test Participant",
            isFromViewer = false,
            kind = "text",
        )

        val localId = outbox.enqueueMedia("thread-1", picked, reply = reply)

        val pending = store.observeThread("thread-1").first().single().message
        assertEquals(localId, pending.id)
        assertEquals("message-1", pending.replyToId)
        assertEquals("send me a picture", pending.replyToText)
        assertEquals("Test Participant", pending.replyToSender)
        assertEquals("text", pending.replyToKind)

        sender.allowMedia = true
        outbox.drain()

        assertEquals(listOf("message-1"), sender.mediaReplyTos)
        val sent = store.observeThread("thread-1").first().single().message
        assertEquals("mid.media.1", sent.id)
        assertEquals(MessageStatus.SENT, sent.status)
        assertEquals("message-1", sent.replyToId)
        assertEquals("send me a picture", sent.replyToText)
        assertEquals("Test Participant", sent.replyToSender)
        assertEquals("text", sent.replyToKind)
    }

    @Test
    fun queuedVoiceNoteReplyKeepsReplySnapshotAndSendsReplyTo() = runBlocking {
        val recording = File(dir.apply { mkdirs() }, "voice-reply.m4a").apply {
            writeBytes(ByteArray(1024) { 2 })
        }
        val reply = ReplySnapshot(
            id = "message-1",
            text = "tell me more",
            senderName = "Test Participant",
            isFromViewer = false,
            kind = "text",
        )

        val localId = outbox.enqueueVoiceNote(
            threadId = "thread-1",
            recording = RecordedVoice(
                file = recording,
                fileName = "voice-reply.m4a",
                mimeType = "audio/mp4",
                durationMs = 1_800,
                waveform = listOf(0.2f, 0.7f),
            ),
            reply = reply,
        )

        val pending = store.observeThread("thread-1").first().single().message
        assertEquals(localId, pending.id)
        assertEquals("audio", pending.kind)
        assertEquals("message-1", pending.replyToId)
        assertEquals("tell me more", pending.replyToText)
        assertEquals("Test Participant", pending.replyToSender)

        sender.allowMedia = true
        outbox.drain()

        assertEquals(listOf("message-1"), sender.mediaReplyTos)
        val sent = store.observeThread("thread-1").first().single().message
        assertEquals("mid.media.1", sent.id)
        assertEquals(MessageStatus.SENT, sent.status)
        assertEquals("audio", sent.kind)
        assertEquals("message-1", sent.replyToId)
        assertEquals("tell me more", sent.replyToText)
        assertEquals("Test Participant", sent.replyToSender)
    }

    private class FakeSender : OutboxSender {
        var failuresLeft = 0
        var allowMedia = false
        var textCalls = 0
        var lastOtid = ""
        val mediaCalls = mutableListOf<Pair<String, String>>()
        val mediaReplyTos = mutableListOf<String>()

        override suspend fun sendText(
            threadId: String,
            text: String,
            replyTo: String,
            otid: String,
            mentionsJson: String,
            forwardedFromThreadId: String,
            forwardedFromOwn: Boolean,
        ): JSONObject {
            if (failuresLeft > 0) {
                failuresLeft--
                error("network unavailable")
            }
            textCalls++
            lastOtid = otid
            return JSONObject()
                .put("message_id", "mid.$textCalls")
                .put("offline_threading_id", otid)
                .put("timestamp_ms", 1_800_000_100_000)
                .put("text", text)
                .put("is_forwarded", forwardedFromThreadId.isNotBlank())
        }

        override suspend fun sendMedia(
            threadId: String,
            filePath: String,
            fileName: String,
            mimeType: String,
            replyTo: String,
            otid: String,
            voice: Boolean,
            waveformJson: String,
            forwardedFromThreadId: String,
            forwardedFromOwn: Boolean,
        ): JSONObject {
            if (!allowMedia) error("media is not used in these tests")
            mediaCalls += threadId to filePath
            mediaReplyTos += replyTo
            return JSONObject()
                .put("message_id", "mid.media.${mediaCalls.size}")
                .put("offline_threading_id", otid)
                .put("timestamp_ms", 1_800_000_100_000)
                .put("is_forwarded", forwardedFromThreadId.isNotBlank())
        }
    }

    private companion object {
        val MAILBOX = """
            {
              "viewer": { "ig_id": "viewer-ig", "username": "me", "name": "Me", "fbid": 111 },
              "threads": [
                {
                  "id": "thread-1",
                  "thread_fbid": "thread-1",
                  "thread_id": "long-thread-1",
                  "thread_key": 222,
                  "title": "Test Participant",
                  "participants": [
                    { "ig_id": "ig-other", "fbid": 222, "name": "Test Participant" }
                  ],
                  "last_activity_ms": 1700000000000,
                  "folder": "PRIMARY",
                  "system_folder": "INBOX"
                },
                {
                  "id": "thread-2",
                  "thread_fbid": "thread-2",
                  "thread_id": "long-thread-2",
                  "thread_key": 333,
                  "title": "Second Participant",
                  "participants": [
                    { "ig_id": "ig-other-2", "fbid": 333, "name": "Second Participant" }
                  ],
                  "last_activity_ms": 1699999000000,
                  "folder": "PRIMARY",
                  "system_folder": "INBOX"
                }
              ]
            }
        """.trimIndent()
    }
}

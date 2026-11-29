package com.goldrift.instadm

import com.goldrift.instadm.data.MessageEditEntry
import com.goldrift.instadm.data.appendEditHistory
import com.goldrift.instadm.data.db.MessageEntity
import com.goldrift.instadm.data.db.MessageWithMedia
import com.goldrift.instadm.data.editHistoryToJson
import com.goldrift.instadm.data.parseEditHistory
import com.goldrift.instadm.data.parseEditHistoryJson
import com.goldrift.instadm.data.parseThreadMessages
import com.goldrift.instadm.data.planServerMessageUpsert
import com.goldrift.instadm.data.previousEditRevisions
import com.goldrift.instadm.ui.chat.ChatMessage
import com.goldrift.instadm.ui.chat.EditHistoryRole
import com.goldrift.instadm.ui.chat.MessageSender
import com.goldrift.instadm.ui.chat.buildEditHistoryTimeline
import com.goldrift.instadm.ui.chat.hasEditHistory
import com.goldrift.instadm.ui.chat.isEdited
import com.goldrift.instadm.ui.chat.toChatMessage
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditHistoryTest {

    @Test
    fun editHistoryJsonRoundTripsSortsAndDropsBlanksAndDuplicates() {
        val raw = JSONArray(
            """
            [
              { "text": "second draft", "timestamp_ms": 2000 },
              { "text": "   ", "timestamp_ms": 2500 },
              { "text": "first draft", "timestamp_ms": 1000 },
              { "text": "second draft", "timestamp_ms": 2000 }
            ]
            """.trimIndent(),
        )

        val parsed = parseEditHistory(raw)
        assertEquals(
            listOf(
                MessageEditEntry("first draft", 1000L),
                MessageEditEntry("second draft", 2000L),
            ),
            parsed,
        )

        val encoded = editHistoryToJson(parsed)
        assertEquals(parsed, parseEditHistoryJson(encoded))
    }

    @Test
    fun appendEditHistoryRecordsPreviousRevisionWithoutDuplicatingTail() {
        val first = appendEditHistory(emptyList(), "hello", 1000L)
        assertEquals(listOf(MessageEditEntry("hello", 1000L)), first)

        val deduped = appendEditHistory(first, "hello", 1000L)
        assertEquals(first, deduped)

        val second = appendEditHistory(first, "hello world", 2000L)
        assertEquals(
            listOf(
                MessageEditEntry("hello", 1000L),
                MessageEditEntry("hello world", 2000L),
            ),
            second,
        )
    }

    @Test
    fun previousEditRevisionsHandlesPriorOnlyAndCurrentIncludedPayloads() {
        val priorOnly = listOf(
            MessageEditEntry("meet at 7", 1000L),
            MessageEditEntry("meet at 7:30", 2000L),
        )
        assertEquals(priorOnly, previousEditRevisions("meet at 8", priorOnly))

        val withCurrent = priorOnly + MessageEditEntry("meet at 8", 3000L)
        assertEquals(priorOnly, previousEditRevisions("meet at 8", withCurrent))

        // Reverting to original text still keeps earlier revisions.
        assertEquals(priorOnly, previousEditRevisions("meet at 7", priorOnly))
        val revertedWithCurrent = priorOnly + MessageEditEntry("meet at 7", 3000L)
        assertEquals(priorOnly, previousEditRevisions("meet at 7", revertedWithCurrent))
    }

    @Test
    fun parseThreadMessagesAndPlanPersistEditHistoryAndFallbackToPrevious() {
        val parsed = parseThreadMessages(
            JSONArray(
                """
                [
                  {
                    "id": "mid.edited",
                    "sender_fbid": 2,
                    "timestamp_ms": 1000,
                    "kind": "text",
                    "text": "final text",
                    "edited_at_ms": 3000,
                    "edit_history": [
                      { "text": "second draft", "timestamp_ms": 2000 },
                      { "text": "first draft", "timestamp_ms": 1000 }
                    ]
                  },
                  {
                    "id": "mid.kept",
                    "sender_fbid": 2,
                    "timestamp_ms": 4000,
                    "kind": "text",
                    "text": "locally edited"
                  }
                ]
                """.trimIndent(),
            ),
        )

        val existingLocal = MessageEntity(
            id = "mid.kept",
            threadId = "t1",
            timestampMs = 4000L,
            kind = "text",
            text = "locally edited",
            editedAt = 5000L,
            editHistoryJson = editHistoryToJson(listOf(MessageEditEntry("before edit", 4000L))),
        )

        val plan = planServerMessageUpsert(
            threadId = "t1",
            parsed = parsed,
            existingById = mapOf("mid.kept" to existingLocal),
            existingByOtid = emptyMap(),
            duplicateAttachmentsByMsgId = emptyMap(),
            existingAttachmentsByMsgId = emptyMap(),
            existingReactionMsgIds = emptySet(),
        )

        val edited = plan.messages.first { it.id == "mid.edited" }
        assertEquals(3000L, edited.editedAt)
        assertEquals(
            listOf(
                MessageEditEntry("first draft", 1000L),
                MessageEditEntry("second draft", 2000L),
            ),
            parseEditHistoryJson(edited.editHistoryJson),
        )

        val kept = plan.messages.first { it.id == "mid.kept" }
        assertEquals(5000L, kept.editedAt)
        assertEquals(
            listOf(MessageEditEntry("before edit", 4000L)),
            parseEditHistoryJson(kept.editHistoryJson),
        )
    }

    @Test
    fun protocolMapperMapsEditedAtAndEditHistoryToChatMessage() {
        val history = listOf(MessageEditEntry("before", 1000L))
        val entity = MessageEntity(
            id = "mid.1",
            threadId = "t1",
            timestampMs = 1000L,
            kind = "text",
            text = "after",
            editedAt = 2000L,
            editHistoryJson = editHistoryToJson(history),
        )

        val mapped = MessageWithMedia(entity, emptyList(), emptyList()).toChatMessage()
        assertEquals(2000L, mapped.editedAt)
        assertEquals(history, mapped.editHistory)
        assertTrue(mapped.isEdited())
        assertTrue(mapped.hasEditHistory())
    }

    @Test
    fun buildEditHistoryTimelineOrdersCurrentFirstDownToOriginal() {
        val message = ChatMessage(
            id = "mid.1",
            text = "meet at 8",
            sender = MessageSender.Them,
            timestamp = "10:00 AM",
            timestampMs = 1000L,
            kind = "text",
            editedAt = 3000L,
            editHistory = listOf(
                MessageEditEntry("meet at 7", 1000L),
                MessageEditEntry("meet at 7:30", 2000L),
            ),
        )

        val timeline = buildEditHistoryTimeline(message)
        assertEquals(3, timeline.size)

        assertEquals(EditHistoryRole.Current, timeline[0].role)
        assertEquals("meet at 8", timeline[0].text)
        assertEquals(3000L, timeline[0].timestampMs)

        assertEquals(EditHistoryRole.Revision, timeline[1].role)
        assertEquals(1, timeline[1].revisionNumber)
        assertEquals("meet at 7:30", timeline[1].text)
        assertEquals(2000L, timeline[1].timestampMs)

        assertEquals(EditHistoryRole.Original, timeline[2].role)
        assertEquals("meet at 7", timeline[2].text)
        assertEquals(1000L, timeline[2].timestampMs)
    }

    @Test
    fun adminNoticeAndUneditedMessageReportNoEditHistory() {
        val plain = ChatMessage(
            id = "mid.plain",
            text = "hello",
            sender = MessageSender.Them,
            timestamp = "10:00 AM",
            timestampMs = 1000L,
            kind = "text",
        )
        assertFalse(plain.isEdited())
        assertFalse(plain.hasEditHistory())
        assertTrue(buildEditHistoryTimeline(plain).isEmpty())

        val admin = plain.copy(
            kind = "admin",
            editedAt = 2000L,
            editHistory = listOf(MessageEditEntry("old", 1000L)),
        )
        assertFalse(admin.isEdited())
        assertFalse(admin.hasEditHistory())
    }
}

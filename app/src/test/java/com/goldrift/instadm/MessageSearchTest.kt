package com.goldrift.instadm

import com.goldrift.instadm.ui.chat.ChatMessage
import com.goldrift.instadm.ui.chat.Contact
import com.goldrift.instadm.ui.chat.Conversation
import com.goldrift.instadm.ui.chat.MessageSender
import com.goldrift.instadm.ui.chat.searchStoredMessages
import org.junit.Assert.assertEquals
import org.junit.Test

/** Local search reads already-loaded messages and keeps enough context to open the chat. */
class MessageSearchTest {
    private fun message(
        id: String,
        text: String,
        timestampMs: Long,
        sender: MessageSender = MessageSender.Them,
        senderName: String = "",
    ) = ChatMessage(
        id = id,
        text = text,
        sender = sender,
        timestamp = "",
        timestampMs = timestampMs,
        senderName = senderName,
    )

    private fun conversation(
        id: String,
        name: String,
        isGroup: Boolean = false,
        messages: List<ChatMessage> = emptyList(),
    ) = Conversation(
        id = id,
        contact = Contact(id = id, name = name, initials = name.take(1)),
        isGroup = isGroup,
        messages = messages,
    )

    private val conversations = listOf(
        conversation(
            id = "thread-maya",
            name = "Maya Chen",
            messages = listOf(
                message("m-1", "the one with the string lights?", 300L),
                message("m-2", "8pm?", 500L, MessageSender.Me),
                message("m-3", "", 600L),
            ),
        ),
        conversation(
            id = "thread-design",
            name = "Design crew",
            isGroup = true,
            messages = listOf(
                message("d-1", "Did you see the deck?", 400L, senderName = "Dev"),
            ),
        ),
    )

    @Test
    fun trimmedUncasedQueryMatchesStoredTextWithConversationContext() {
        val results = searchStoredMessages(conversations, "  LIGHTS ")

        assertEquals(1, results.size)
        assertEquals("thread-maya", results[0].threadId)
        assertEquals("Maya Chen", results[0].conversationName)
        assertEquals("m-1", results[0].messageId)
        assertEquals("the one with the string lights?", results[0].text)
        assertEquals(MessageSender.Them, results[0].sender)
    }

    @Test
    fun resultsAreNewestFirstAcrossConversations() {
        val results = searchStoredMessages(conversations, "the")

        assertEquals(listOf("d-1", "m-1"), results.map { it.messageId })
        assertEquals(listOf("Design crew", "Maya Chen"), results.map { it.conversationName })
        assertEquals("Dev", results[0].senderName)
        assertEquals(true, results[0].isGroup)
    }

    @Test
    fun blankAndUnknownQueriesReturnNothing() {
        assertEquals(emptyList<Any>(), searchStoredMessages(conversations, "   "))
        assertEquals(emptyList<Any>(), searchStoredMessages(conversations, "not in here"))
    }

    @Test
    fun limitCapsResultsAfterSorting() {
        val results = searchStoredMessages(conversations, "the", limit = 1)

        assertEquals(listOf("d-1"), results.map { it.messageId })
    }
}

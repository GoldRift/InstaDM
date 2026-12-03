package com.goldrift.instadm.ui.chat

import java.util.Locale

/** One hit from the messages already loaded into the inbox's conversations. */
data class MessageSearchResult(
    val threadId: String,
    val conversationName: String,
    val isGroup: Boolean,
    val contact: Contact,
    val participants: List<ConversationParticipant>,
    val messageId: String,
    val text: String,
    val sender: MessageSender,
    val senderName: String,
    val timestampMs: Long,
)

/** Keeps a search bounded when many chats have been opened in one process. */
internal const val MAX_MESSAGE_SEARCH_RESULTS = 50

/** Collapses whitespace and case so a typed fragment matches stored text. */
internal fun normalizeMessageQuery(query: String): String =
    query.trim().lowercase(Locale.ROOT)

/**
 * Searches the text of loaded messages only. No protocol call is made, so the
 * result set cannot change while the search screen is open except through the
 * inbox state that produced [conversations].
 */
fun searchStoredMessages(
    conversations: List<Conversation>,
    query: String,
    limit: Int = MAX_MESSAGE_SEARCH_RESULTS,
): List<MessageSearchResult> {
    val needle = normalizeMessageQuery(query)
    if (needle.isEmpty() || limit <= 0) return emptyList()
    return buildList {
        for (conversation in conversations) {
            for (message in conversation.messages) {
                val text = message.text.trim()
                if (text.isEmpty() || !normalizeMessageQuery(text).contains(needle)) continue
                add(
                    MessageSearchResult(
                        threadId = conversation.id,
                        conversationName = conversation.contact.name,
                        isGroup = conversation.isGroup,
                        contact = conversation.contact,
                        participants = conversation.participants,
                        messageId = message.id,
                        text = text,
                        sender = message.sender,
                        senderName = message.senderName,
                        timestampMs = message.timestampMs,
                    ),
                )
            }
        }
    }
        .sortedByDescending { it.timestampMs }
        .take(limit)
}

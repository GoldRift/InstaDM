package com.goldrift.instadm.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Shortcut
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.goldrift.instadm.R
import com.goldrift.instadm.data.ShareEnqueueResult
import com.goldrift.instadm.ui.components.AppBottomSheet
import com.goldrift.instadm.ui.components.CircleSearchField
import com.goldrift.instadm.ui.components.ConversationAvatar
import com.goldrift.instadm.ui.components.InlineBanner
import com.goldrift.instadm.ui.components.SelectionIndicator
import com.goldrift.instadm.ui.components.SheetHeader
import com.goldrift.instadm.ui.components.confirm
import com.goldrift.instadm.ui.components.reject
import com.goldrift.instadm.ui.components.toggle
import com.goldrift.instadm.ui.share.filterShareConversations
import kotlinx.coroutines.launch

/**
 * Bottom sheet that lets the viewer pick one or more existing conversations
 * to forward a message to.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ForwardMessageSheet(
    message: ChatMessage,
    conversations: List<Conversation>,
    onForward: suspend (List<String>) -> ShareEnqueueResult,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val resources = LocalResources.current

    var query by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var forwarding by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val available = remember(conversations) {
        conversations.filter { it.draftRecipientFbid.isBlank() }
    }
    val filtered = remember(available, query) {
        filterShareConversations(available, query)
    }
    val previewSummary = remember(message, resources) {
        forwardText(message).ifBlank {
            val kind = message.kind.ifBlank { message.media.firstOrNull()?.type.orEmpty() }
            mediaNoun(kind)?.let { resources.getString(it) }.orEmpty()
        }
    }

    AppBottomSheet(
        onDismissRequest = { if (!forwarding) onDismiss() },
        gesturesEnabled = !forwarding,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            SheetHeader(
                title = stringResource(R.string.chat_forward_title),
                icon = Icons.AutoMirrored.Rounded.Shortcut,
                supporting = previewSummary.ifBlank { null },
                horizontalPadding = 0.dp,
            )

            Spacer(Modifier.height(14.dp))

            CircleSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.chat_forward_search_placeholder),
                enabled = !forwarding,
                modifier = Modifier.fillMaxWidth(),
            )

            errorMessage?.let { messageText ->
                Spacer(Modifier.height(10.dp))
                InlineBanner(
                    text = messageText,
                    icon = Icons.Rounded.ErrorOutline,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    onDismiss = { errorMessage = null },
                )
            }

            Spacer(Modifier.height(12.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(
                            if (available.isEmpty()) {
                                R.string.chat_forward_empty
                            } else {
                                R.string.chat_forward_no_matches
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(
                        items = filtered,
                        key = { it.id },
                        contentType = { "conversation" },
                    ) { item ->
                        val selected = item.id in selectedIds
                        ForwardConversationRow(
                            conversation = item,
                            selected = selected,
                            enabled = !forwarding,
                            onToggle = {
                                haptic.toggle(!selected)
                                selectedIds = if (selected) {
                                    selectedIds - item.id
                                } else {
                                    selectedIds + item.id
                                }
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = {
                    if (forwarding || selectedIds.isEmpty()) return@Button
                    forwarding = true
                    errorMessage = null
                    scope.launch {
                        val result = runCatching { onForward(selectedIds.toList()) }
                        forwarding = false
                        result.onSuccess { enqueue ->
                            if (enqueue.queuedThreadIds.isNotEmpty()) {
                                haptic.confirm()
                                onDismiss()
                            } else {
                                haptic.reject()
                                errorMessage = enqueue.lastMediaError
                                    ?: resources.getString(R.string.chat_forward_failed)
                            }
                        }.onFailure { error ->
                            haptic.reject()
                            errorMessage = error.message?.takeIf { it.isNotBlank() }
                                ?: resources.getString(R.string.chat_forward_failed)
                        }
                    }
                },
                enabled = !forwarding && selectedIds.isNotEmpty(),
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
            ) {
                if (forwarding) {
                    LoadingIndicator(modifier = Modifier.size(20.dp))
                } else {
                    Text(
                        text = if (selectedIds.isEmpty()) {
                            stringResource(R.string.chat_forward_send)
                        } else {
                            pluralStringResource(
                                R.plurals.chat_forward_send_count,
                                selectedIds.size,
                                selectedIds.size,
                            )
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ForwardConversationRow(
    conversation: Conversation,
    selected: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = selected,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ConversationAvatar(
                contact = conversation.contact,
                isGroup = conversation.isGroup,
                participants = conversation.participants,
                size = 44.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = conversation.contact.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (conversation.isGroup && conversation.participants.isNotEmpty()) {
                    val subtitle = conversation.participants
                        .take(3)
                        .joinToString(", ") { it.displayName }
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            SelectionIndicator(selected = selected)
        }
    }
}

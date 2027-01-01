package com.goldrift.instadm.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.goldrift.instadm.R
import com.goldrift.instadm.ui.chat.MessageSearchResult
import com.goldrift.instadm.ui.chat.MessageSender
import com.goldrift.instadm.ui.chat.sampleConversations
import com.goldrift.instadm.ui.chat.formatInboxTime
import com.goldrift.instadm.ui.chat.searchStoredMessages
import com.goldrift.instadm.ui.components.ConversationAvatar
import com.goldrift.instadm.ui.components.ExpressiveStateBadge
import com.goldrift.instadm.ui.components.SheetSearchTopBar
import com.goldrift.instadm.ui.components.SheetSurfaceScaffold
import com.goldrift.instadm.ui.components.sheetListBottomPadding
import com.goldrift.instadm.ui.theme.InstaDMTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private sealed interface MessageSearchState {
    data object Idle : MessageSearchState
    data class Searching(val previous: List<MessageSearchResult>? = null) : MessageSearchState
    data class Found(val results: List<MessageSearchResult>) : MessageSearchState
    data class Failed(val message: String) : MessageSearchState
}

private const val MESSAGE_SEARCH_DEBOUNCE_MS = 300L

/**
 * Searches cached message text. A result opens its chat; nothing here calls the
 * protocol, so the search works offline.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MessageSearchScreen(
    search: suspend (query: String) -> List<MessageSearchResult>,
    onPick: (result: MessageSearchResult) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var state by remember { mutableStateOf<MessageSearchState>(MessageSearchState.Idle) }
    var retryToken by remember { mutableIntStateOf(0) }
    val focusRequester = remember { FocusRequester() }
    val searchErrorFallback = stringResource(R.string.search_error)

    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    LaunchedEffect(query, retryToken) {
        val needle = query.trim()
        if (needle.isEmpty()) {
            state = MessageSearchState.Idle
            return@LaunchedEffect
        }
        val previous = when (val current = state) {
            is MessageSearchState.Found -> current.results
            is MessageSearchState.Searching -> current.previous
            else -> null
        }
        state = MessageSearchState.Searching(previous)
        delay(MESSAGE_SEARCH_DEBOUNCE_MS)
        state = try {
            MessageSearchState.Found(search(needle))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            MessageSearchState.Failed(
                error.message?.takeIf { it.isNotBlank() } ?: searchErrorFallback,
            )
        }
    }

    SheetSurfaceScaffold(
        modifier = modifier,
        surfaceModifier = Modifier.imePadding(),
        topBar = {
            SheetSearchTopBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = stringResource(R.string.message_search_hint),
                onBack = onBack,
                focusRequester = focusRequester,
                loading = state is MessageSearchState.Searching,
            )
        },
    ) {
        when (val current = state) {
            MessageSearchState.Idle -> MessageSearchHint(
                badgeShape = MaterialShapes.Cookie7Sided.toShape(),
                badgeIcon = Icons.Rounded.Forum,
                badgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                badgeIconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                text = stringResource(R.string.message_search_prompt),
            )

            is MessageSearchState.Searching -> if (current.previous.isNullOrEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    val loading = stringResource(R.string.search_searching)
                    LoadingIndicator(
                        modifier = Modifier.semantics { contentDescription = loading },
                    )
                }
            } else {
                MessageResults(
                    results = current.previous,
                    query = query.trim(),
                    onPick = onPick,
                )
            }

            is MessageSearchState.Failed -> MessageSearchHint(
                badgeShape = MaterialShapes.SoftBurst.toShape(),
                badgeIcon = Icons.Rounded.CloudOff,
                badgeContainerColor = MaterialTheme.colorScheme.errorContainer,
                badgeIconTint = MaterialTheme.colorScheme.onErrorContainer,
                text = current.message,
                actionLabel = stringResource(R.string.inbox_retry),
                onAction = { retryToken++ },
            )

            is MessageSearchState.Found -> if (current.results.isEmpty()) {
                MessageSearchHint(
                    badgeShape = MaterialShapes.Clover4Leaf.toShape(),
                    badgeIcon = Icons.Rounded.SearchOff,
                    badgeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    badgeIconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    text = stringResource(R.string.message_search_no_results, query.trim()),
                )
            } else {
                MessageResults(
                    results = current.results,
                    query = query.trim(),
                    onPick = onPick,
                )
            }
        }
    }
}

@Composable
private fun MessageResults(
    results: List<MessageSearchResult>,
    query: String,
    onPick: (MessageSearchResult) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = sheetListBottomPadding(extra = 16.dp),
        ),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        itemsIndexed(
            items = results,
            key = { _, result -> result.messageId },
            contentType = { _, _ -> "message_result" },
        ) { index, result ->
            MessageResultRow(
                result = result,
                query = query,
                shapes = ListItemDefaults.segmentedShapes(
                    index = index,
                    count = results.size,
                ),
                onClick = { onPick(result) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MessageResultRow(
    result: MessageSearchResult,
    query: String,
    shapes: ListItemShapes,
    onClick: () -> Unit,
) {
    val highlightColor = MaterialTheme.colorScheme.onSurface
    val highlightedText = remember(result.text, query, highlightColor) {
        val source = result.text
        if (query.isEmpty()) return@remember androidx.compose.ui.text.AnnotatedString(source)
        buildAnnotatedString {
            append(source)
            var start = source.indexOf(query, ignoreCase = true)
            val style = SpanStyle(
                fontWeight = FontWeight.SemiBold,
                color = highlightColor,
            )
            while (start >= 0) {
                addStyle(style, start, start + query.length)
                start = source.indexOf(query, start + query.length, ignoreCase = true)
            }
        }
    }
    val timeLabel = remember(result.timestampMs) { formatInboxTime(result.timestampMs) }
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        modifier = Modifier.testTag("message_search_result"),
        leadingContent = {
            ConversationAvatar(
                contact = result.contact,
                isGroup = result.isGroup,
                participants = result.participants,
                size = 48.dp,
            )
        },
        supportingContent = {
            val sender = if (result.sender == MessageSender.Me) {
                stringResource(R.string.chat_you)
            } else {
                result.senderName.ifBlank { stringResource(R.string.chat_someone) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = sender,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Text(
                    text = highlightedText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        colors = ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        content = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = result.conversationName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (result.isGroup) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.Forum,
                        contentDescription = stringResource(R.string.notification_group_chat),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MessageSearchHint(
    badgeShape: Shape,
    badgeIcon: ImageVector,
    badgeContainerColor: Color,
    badgeIconTint: Color,
    text: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ExpressiveStateBadge(
            shape = badgeShape,
            icon = badgeIcon,
            containerColor = badgeContainerColor,
            iconTint = badgeIconTint,
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null) {
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onAction,
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Preview(name = "Message search light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MessageSearchLightPreview() {
    InstaDMTheme(darkTheme = false, dynamicColor = false) {
        MessageSearchScreen(
            search = { query -> searchStoredMessages(sampleConversations(), query) },
            onPick = {},
            onBack = {},
        )
    }
}

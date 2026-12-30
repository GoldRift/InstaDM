package com.goldrift.instadm.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.goldrift.instadm.R
import com.goldrift.instadm.ui.chat.MessageSearchResult
import com.goldrift.instadm.ui.chat.MessageSender
import com.goldrift.instadm.ui.chat.sampleConversations
import com.goldrift.instadm.ui.chat.searchStoredMessages
import com.goldrift.instadm.ui.components.ConversationAvatar
import com.goldrift.instadm.ui.components.ExpressiveStateBadge
import com.goldrift.instadm.ui.components.SheetSearchTopBar
import com.goldrift.instadm.ui.components.SheetSurfaceScaffold
import com.goldrift.instadm.ui.components.sheetListBottomPadding
import com.goldrift.instadm.ui.theme.InstaDMTheme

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
    var results by remember { mutableStateOf<List<MessageSearchResult>>(emptyList()) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    LaunchedEffect(query) { results = search(query) }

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
            )
        },
    ) {
            when {
                query.isBlank() -> MessageSearchHint(
                    badgeShape = MaterialShapes.Cookie7Sided.toShape(),
                    badgeIcon = Icons.Rounded.Forum,
                    badgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    badgeIconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    text = stringResource(R.string.message_search_prompt),
                )

                results.isEmpty() -> MessageSearchHint(
                    badgeShape = MaterialShapes.Clover4Leaf.toShape(),
                    badgeIcon = Icons.Rounded.SearchOff,
                    badgeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    badgeIconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    text = stringResource(R.string.message_search_no_results, query.trim()),
                )

                else -> {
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
                                shapes = ListItemDefaults.segmentedShapes(
                                    index = index,
                                    count = results.size,
                                ),
                                onClick = { onPick(result) },
                            )
                        }
                    }
                }
            }    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MessageResultRow(
    result: MessageSearchResult,
    shapes: ListItemShapes,
    onClick: () -> Unit,
) {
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
            Text(
                text = stringResource(R.string.inbox_sender_prefix, sender, result.text),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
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

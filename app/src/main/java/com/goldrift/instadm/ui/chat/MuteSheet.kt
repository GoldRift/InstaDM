package com.goldrift.instadm.ui.chat

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.goldrift.instadm.R
import com.goldrift.instadm.ui.components.ConversationAvatar
import com.goldrift.instadm.ui.components.InlineBanner
import com.goldrift.instadm.ui.components.confirm
import com.goldrift.instadm.ui.components.reject
import com.goldrift.instadm.ui.theme.InstaDMTheme
import kotlinx.coroutines.launch

/**
 * Expressive sheet for muting a conversation for a chosen duration or unmuting
 * a muted conversation. Shared by the inbox long-press menu and the chat top bar.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MuteConversationSheet(
    conversation: Conversation,
    onSetMuted: suspend (muteSeconds: Int) -> String?,
    onDismiss: () -> Unit,
) {
    var busy by remember(conversation.id) { mutableStateOf(false) }
    var errorMessage by remember(conversation.id) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    fun submit(muteSeconds: Int) {
        if (busy) return
        busy = true
        errorMessage = null
        scope.launch {
            val error = onSetMuted(muteSeconds)
            busy = false
            if (error == null) {
                haptic.confirm()
                onDismiss()
            } else {
                haptic.reject()
                errorMessage = error
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!busy) onDismiss() },
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        MuteSheetContent(
            conversation = conversation,
            busy = busy,
            errorMessage = errorMessage,
            onDismissError = { errorMessage = null },
            onSelectMuteSeconds = ::submit,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MuteSheetContent(
    conversation: Conversation,
    busy: Boolean,
    errorMessage: String?,
    onDismissError: () -> Unit,
    onSelectMuteSeconds: (Int) -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ConversationAvatar(
                contact = conversation.contact,
                isGroup = conversation.isGroup,
                participants = conversation.participants,
                size = 48.dp,
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = conversation.contact.name,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(
                        if (conversation.isMuted) {
                            R.string.mute_sheet_status_muted
                        } else {
                            R.string.mute_sheet_subtitle
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (busy) {
                Spacer(Modifier.width(12.dp))
                LoadingIndicator(modifier = Modifier.size(28.dp))
            }
        }

        AnimatedVisibility(
            visible = errorMessage != null,
            enter = expandVertically(motion.defaultSpatialSpec()) +
                fadeIn(motion.defaultEffectsSpec()),
            exit = shrinkVertically(motion.defaultSpatialSpec()) +
                fadeOut(motion.defaultEffectsSpec()),
        ) {
            val message = errorMessage ?: return@AnimatedVisibility
            InlineBanner(
                text = message,
                icon = Icons.Rounded.ErrorOutline,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                onDismiss = onDismissError,
            )
        }

        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            if (conversation.isMuted) {
                MuteActionRow(
                    icon = Icons.Rounded.NotificationsActive,
                    label = stringResource(R.string.mute_unmute_action),
                    supporting = stringResource(R.string.mute_unmute_supporting),
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                    enabled = !busy,
                    onClick = { onSelectMuteSeconds(UNMUTE_SECONDS) },
                )
            } else {
                val durations = MuteDuration.entries
                durations.forEachIndexed { index, duration ->
                    val isForever = duration == MuteDuration.Forever
                    MuteActionRow(
                        icon = duration.icon(),
                        label = stringResource(duration.labelRes()),
                        supporting = stringResource(duration.supportingRes()),
                        iconContainerColor = if (isForever) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        iconContentColor = if (isForever) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        shapes = ListItemDefaults.segmentedShapes(
                            index = index,
                            count = durations.size,
                        ),
                        enabled = !busy,
                        onClick = { onSelectMuteSeconds(duration.seconds) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MuteActionRow(
    icon: ImageVector,
    label: String,
    supporting: String,
    iconContainerColor: Color,
    iconContentColor: Color,
    shapes: ListItemShapes,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        enabled = enabled,
        shapes = shapes,
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(iconContainerColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconContentColor,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
        supportingContent = { Text(supporting) },
        colors = ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        content = {
            Text(text = label, style = MaterialTheme.typography.titleMedium)
        },
    )
}

private fun MuteDuration.icon(): ImageVector = when (this) {
    MuteDuration.OneHour -> Icons.Rounded.Timer
    MuteDuration.EightHours -> Icons.Rounded.Bedtime
    MuteDuration.TwentyFourHours -> Icons.Rounded.Today
    MuteDuration.Forever -> Icons.Rounded.NotificationsOff
}

@StringRes
private fun MuteDuration.labelRes(): Int = when (this) {
    MuteDuration.OneHour -> R.string.mute_duration_1h
    MuteDuration.EightHours -> R.string.mute_duration_8h
    MuteDuration.TwentyFourHours -> R.string.mute_duration_24h
    MuteDuration.Forever -> R.string.mute_duration_forever
}

@StringRes
private fun MuteDuration.supportingRes(): Int = when (this) {
    MuteDuration.OneHour -> R.string.mute_duration_1h_supporting
    MuteDuration.EightHours -> R.string.mute_duration_8h_supporting
    MuteDuration.TwentyFourHours -> R.string.mute_duration_24h_supporting
    MuteDuration.Forever -> R.string.mute_duration_forever_supporting
}

@Preview(showBackground = true)
@Composable
private fun MuteSheetPreviewUnmuted() {
    InstaDMTheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            MuteSheetContent(
                conversation = sampleConversations().first(),
                busy = false,
                errorMessage = null,
                onDismissError = {},
                onSelectMuteSeconds = {},
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MuteSheetPreviewMuted() {
    InstaDMTheme(dynamicColor = false, darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            MuteSheetContent(
                conversation = sampleConversations().first().copy(isMuted = true),
                busy = false,
                errorMessage = null,
                onDismissError = {},
                onSelectMuteSeconds = {},
            )
        }
    }
}

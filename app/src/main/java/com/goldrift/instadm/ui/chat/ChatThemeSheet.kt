package com.goldrift.instadm.ui.chat

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.goldrift.instadm.R
import com.goldrift.instadm.ui.components.AppBottomSheet
import com.goldrift.instadm.ui.components.SheetHeader
import com.goldrift.instadm.ui.theme.LocalDarkTheme
import com.goldrift.instadm.ui.theme.LocalMessageBubbleColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Draws a chat theme's solid thread background and optional wallpaper image. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChatThemeBackdrop(palette: ChatThemePalette, modifier: Modifier = Modifier) {
    val background by animateColorAsState(
        targetValue = palette.canvasBackground,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "chatThemeBackdropColor",
    )
    Box(modifier = modifier.background(background)) {
        val url = palette.canvasImageUrl
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChatThemeSheet(
    threadId: String,
    activeThemeId: String,
    loadThemes: suspend () -> ChatThemeCatalog?,
    onApply: suspend (String) -> String?,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var catalog by remember(threadId) { mutableStateOf<ChatThemeCatalog?>(null) }
    var loading by remember(threadId) { mutableStateOf(true) }
    var applyingId by remember(threadId) { mutableStateOf<String?>(null) }
    var error by remember(threadId) { mutableStateOf<String?>(null) }

    suspend fun reloadThemes() {
        loading = true
        catalog = try {
            loadThemes()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            null
        } finally {
            loading = false
        }
    }

    LaunchedEffect(threadId) {
        error = null
        reloadThemes()
    }

    AppBottomSheet(
        onDismissRequest = onDismiss,
        gesturesEnabled = applyingId == null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp),
        ) {
            SheetHeader(
                title = stringResource(R.string.chat_theme_title),
                icon = Icons.Rounded.Palette,
            )
            if (error != null) {
                Text(
                    text = error!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
            when {
                loading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingIndicator()
                }
                catalog == null -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.chat_theme_load_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = { scope.launch { reloadThemes() } },
                        shapes = androidx.compose.material3.ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(R.string.chat_theme_retry))
                    }
                }
                else -> {
                    val darkTheme = LocalDarkTheme.current
                    val defaultBubbles = LocalMessageBubbleColors.current
                    val options = remember(catalog) {
                        selectableThemeOptions(catalog!!.options)
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 132.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 520.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = DefaultChatThemeID) {
                            ThemeTile(
                                name = stringResource(R.string.chat_theme_default),
                                bubbleColors = listOf(defaultBubbles.outgoing),
                                backgroundUrl = null,
                                iconUrl = null,
                                isDefaultTile = true,
                                selected = activeThemeId.isBlank() ||
                                    activeThemeId == DefaultChatThemeID,
                                applying = applyingId == DefaultChatThemeID,
                                onClick = {
                                    if (applyingId != null) return@ThemeTile
                                    applyingId = DefaultChatThemeID
                                    scope.launch {
                                        val failure = onApply(DefaultChatThemeID)
                                        applyingId = null
                                        if (failure == null) {
                                            error = null
                                            onDismiss()
                                        } else {
                                            error = failure
                                        }
                                    }
                                },
                            )
                        }
                        items(
                            items = options,
                            key = { it.id },
                            contentType = { "theme" },
                        ) { rawOption ->
                            val option = rawOption.forColorMode(darkTheme)
                            val selected = option.id == activeThemeId
                            ThemeTile(
                                name = option.name.ifBlank { option.subtitle },
                                bubbleColors = option.gradientColors.mapNotNull(::chatThemeColor),
                                backgroundUrl = option.backgroundAsset?.preferredUrl,
                                iconUrl = option.iconUrl,
                                isDefaultTile = false,
                                selected = selected,
                                applying = applyingId == option.id,
                                onClick = {
                                    if (applyingId != null || selected) return@ThemeTile
                                    applyingId = option.id
                                    scope.launch {
                                        val failure = onApply(option.id)
                                        applyingId = null
                                        if (failure == null) {
                                            error = null
                                            onDismiss()
                                        } else {
                                            error = failure
                                        }
                                    }
                                },
                            )
                        }
                    }
                    val subtitle = options.firstOrNull { it.id == activeThemeId }?.subtitle
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ThemeTile(
    name: String,
    bubbleColors: List<Color>,
    backgroundUrl: String?,
    iconUrl: String?,
    isDefaultTile: Boolean,
    selected: Boolean,
    applying: Boolean,
    onClick: () -> Unit,
) {
    val fallbackBrush = SolidColor(MaterialTheme.colorScheme.surfaceContainerHigh)
    val bubbleBrush = remember(bubbleColors) {
        when {
            bubbleColors.size >= 2 -> Brush.linearGradient(bubbleColors)
            bubbleColors.size == 1 -> SolidColor(bubbleColors[0])
            else -> null
        }
    }
    val hasBackground = !backgroundUrl.isNullOrBlank()
    val previewColor = bubbleBrush ?: SolidColor(MaterialTheme.colorScheme.primary)
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = if (selected) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        },
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .selectable(
                    selected = selected,
                    role = Role.RadioButton,
                    onClick = onClick,
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.35f)
                    .background(
                        if (isDefaultTile || hasBackground) {
                            fallbackBrush
                        } else {
                            previewColor
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (hasBackground) {
                    AsyncImage(
                        model = backgroundUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                }
                if (isDefaultTile || hasBackground) {
                    Column(
                        modifier = Modifier
                            .matchParentSize()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Start)
                                .width(44.dp)
                                .height(12.dp)
                                .clip(CircleShape)
                                .background(
                                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                                        alpha = 0.9f,
                                    ),
                                ),
                        )
                        Spacer(Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .align(Alignment.End)
                                .width(54.dp)
                                .height(12.dp)
                                .clip(CircleShape)
                                .background(previewColor),
                        )
                    }
                }
                if (!iconUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = iconUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(38.dp),
                    )
                }
                if (applying) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(28.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            LoadingIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                } else if (selected) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(22.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
            Text(
                text = name,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

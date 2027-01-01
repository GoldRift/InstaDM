package com.goldrift.instadm.ui.chat

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward5
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.IconToggleButtonShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import androidx.media3.ui.compose.state.rememberMuteButtonState
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import androidx.media3.ui.compose.state.rememberPlaybackSpeedState
import androidx.media3.ui.compose.state.rememberProgressStateWithTickInterval
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.goldrift.instadm.R
import com.goldrift.instadm.data.MessageMedia
import com.goldrift.instadm.ui.components.segmentFrequentTick
import com.goldrift.instadm.ui.components.segmentTick
import com.goldrift.instadm.ui.components.thresholdActivated
import com.goldrift.instadm.ui.components.toggle
import com.goldrift.instadm.ui.theme.InstaDMTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.sign
import kotlin.time.Duration.Companion.milliseconds

internal val MediaViewerRequestSaver = Saver<MediaViewerRequest?, String>(
    save = { request -> request?.let(::encodeMediaViewerRequest) },
    restore = { encoded -> decodeMediaViewerRequest(encoded) },
)

/**
 * Full-screen in-window media viewer for photos, stickers, GIFs, videos, and
 * reels. Runs inside the host window rather than a separate Dialog so vertical
 * swipe-to-dismiss and system predictive back reveal the live chat underneath.
 */
@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MediaViewerOverlay(
    request: MediaViewerRequest?,
    loadMedia: MediaLoader?,
    voicePlayer: VoicePlayer,
    dynamicColor: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onPageChanged: (Int) -> Unit = {},
) {
    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = request,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            (fadeIn(motion.fastEffectsSpec()) +
                scaleIn(initialScale = 0.94f, animationSpec = motion.defaultSpatialSpec())) togetherWith
                (fadeOut(motion.fastEffectsSpec()) +
                    scaleOut(targetScale = 0.94f, animationSpec = motion.fastSpatialSpec()))
        },
        contentKey = { active -> active?.let { it.threadId to it.items } },
        label = "mediaViewerOverlay",
    ) { active ->
        if (active != null) {
            key(active.threadId, active.items) {
                InstaDMTheme(darkTheme = true, dynamicColor = dynamicColor) {
                    MediaViewerContent(
                        request = active,
                        loadMedia = loadMedia,
                        voicePlayer = voicePlayer,
                        onPageChanged = onPageChanged,
                        onDismiss = onDismiss,
                    )
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MediaViewerContent(
    request: MediaViewerRequest,
    loadMedia: MediaLoader?,
    voicePlayer: VoicePlayer,
    onPageChanged: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val motion = MaterialTheme.motionScheme

    // Force light-on-dark system bar icons over the dark viewer regardless of app theme.
    DisposableEffect(view) {
        val window = context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previousLightStatus = controller?.isAppearanceLightStatusBars
        val previousLightNav = controller?.isAppearanceLightNavigationBars
        if (controller != null) {
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
        onDispose {
            if (controller != null) {
                if (previousLightStatus != null) {
                    controller.isAppearanceLightStatusBars = previousLightStatus
                }
                if (previousLightNav != null) {
                    controller.isAppearanceLightNavigationBars = previousLightNav
                }
            }
        }
    }

    if (request.items.isEmpty()) return

    val safeInitial = request.initialIndex.coerceIn(0, (request.items.size - 1).coerceAtLeast(0))
    // Key the pager state on the window shape so an oversized gallery sliced during
    // state restoration starts at the rebased initialIndex instead of the pre-slice index.
    val pagerState = key(request.items.firstOrNull()?.key, request.items.size) {
        rememberPagerState(
            initialPage = safeInitial,
            pageCount = { request.items.size },
        )
    }
    val latestOnPageChanged by rememberUpdatedState(onPageChanged)
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page -> latestOnPageChanged(page) }
    }
    val currentItem = request.items.getOrElse(pagerState.currentPage) { request.items.first() }
    val readyFiles = remember { mutableStateMapOf<String, File>() }
    val currentReadyFile = readyFiles[currentItem.key]

    val initialMedia = request.items.getOrNull(safeInitial)?.media
    var chromeVisible by rememberSaveable {
        mutableStateOf(initialMedia?.isVideo == true || initialMedia?.type == "gif")
    }
    var activePageZoomed by remember { mutableStateOf(false) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(pagerState.settledPage) {
        activePageZoomed = false
    }

    // Predictive back gesture state.
    val navigationState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = navigationState,
        isBackEnabled = true,
        onBackCompleted = onDismiss,
    )
    val backProgress = remember { Animatable(0f) }
    val backEdge = remember { mutableStateOf(NavigationEvent.EDGE_LEFT) }
    LaunchedEffect(navigationState) {
        snapshotFlow {
            val event = (navigationState.transitionState as? NavigationEventTransitionState.InProgress)
                ?.latestEvent
            (event?.progress?.coerceIn(0f, 1f) ?: 0f) to
                (event?.swipeEdge ?: NavigationEvent.EDGE_LEFT)
        }.collectLatest { (progress, edge) ->
            backEdge.value = edge
            backProgress.animateTo(progress, motion.fastSpatialSpec())
        }
    }

    // Vertical swipe-to-dismiss state.
    val dragOffsetY = remember { Animatable(0f) }
    var dismissing by remember { mutableStateOf(false) }

    val latestZoomed = rememberUpdatedState(activePageZoomed)
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    val containerHeightPx = containerSize.height.toFloat().coerceAtLeast(1f)
    val chromeAlpha: () -> Float = {
        val drag = mediaDismissTransform(dragOffsetY.value, containerHeightPx)
        val back = (1f - backProgress.value * 4f).coerceIn(0f, 1f)
        (drag.chromeAlpha * back).coerceIn(0f, 1f)
    }

    val dismissThresholdPx = with(density) { 120.dp.toPx() }
    val flingVelocityPx = with(density) { 900.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            // Absorb stray touches so nothing reaches the underlying chat screen.
            .pointerInput(Unit) {
                detectTapGestures(onTap = { chromeVisible = !chromeVisible })
            },
    ) {
        // Dark tonal backdrop that fades smoothly to reveal the live chat behind.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val drag = mediaDismissTransform(dragOffsetY.value, containerHeightPx)
                    val back = (1f - 0.65f * backProgress.value).coerceIn(0f, 1f)
                    alpha = (drag.backdropAlpha * back).coerceIn(0f, 1f)
                }
                .background(ViewerBackdropColor),
        )

        // Media canvas with vertical swipe-to-dismiss and predictive back transform.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val progress = backProgress.value
                    val drag = mediaDismissTransform(dragOffsetY.value, containerHeightPx)
                    val widthPx = containerSize.width.toFloat().coerceAtLeast(1f)
                    val shiftX = (if (backEdge.value == NavigationEvent.EDGE_LEFT) 1f else -1f) *
                        progress * (widthPx * 0.08f)
                    val scale = (drag.scale * (1f - 0.14f * progress)).coerceIn(0.72f, 1f)
                    val corner = maxOf(drag.cornerDp, 28f * progress)
                    translationX = shiftX
                    translationY = dragOffsetY.value
                    scaleX = scale
                    scaleY = scale
                    clip = corner > 0f
                    shape = RoundedCornerShape(corner.dp)
                }
                .pointerInput(dismissThresholdPx, flingVelocityPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (dismissing || latestZoomed.value) return@awaitEachGesture
                        val touchSlop = viewConfiguration.touchSlop
                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)
                        var totalDx = 0f
                        var totalDy = 0f
                        var lockedVertical = false
                        var armedHaptic = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val activeChanges = event.changes.filter { it.pressed }
                            if (activeChanges.isEmpty()) break
                            if (activeChanges.size > 1 || latestZoomed.value) {
                                // Yield immediately to multi-touch pinch or zoomed pan.
                                if (lockedVertical) {
                                    scope.launch {
                                        dragOffsetY.animateTo(0f, motion.defaultSpatialSpec())
                                    }
                                }
                                return@awaitEachGesture
                            }
                            val change = activeChanges.firstOrNull { it.id == down.id }
                                ?: activeChanges.first()
                            if (change.isConsumed) {
                                if (lockedVertical) {
                                    scope.launch {
                                        dragOffsetY.animateTo(0f, motion.defaultSpatialSpec())
                                    }
                                }
                                return@awaitEachGesture
                            }
                            val delta = change.positionChange()
                            if (!lockedVertical) {
                                totalDx += delta.x
                                totalDy += delta.y
                                val absDx = abs(totalDx)
                                val absDy = abs(totalDy)
                                if (absDx > touchSlop || absDy > touchSlop) {
                                    if (absDy > absDx * 1.15f) {
                                        lockedVertical = true
                                    } else {
                                        // Let HorizontalPager or system edge gestures handle horizontal swipes.
                                        return@awaitEachGesture
                                    }
                                }
                            }
                            if (lockedVertical) {
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val nextOffset = dragOffsetY.value + delta.y
                                if (!armedHaptic && abs(nextOffset) >= dismissThresholdPx) {
                                    armedHaptic = true
                                    haptic.thresholdActivated()
                                }
                                scope.launch { dragOffsetY.snapTo(nextOffset) }
                            }
                        }

                        if (lockedVertical) {
                            val velocityY = velocityTracker.calculateVelocity().y
                            val currentOffset = dragOffsetY.value
                            if (
                                shouldDismissMedia(
                                    offsetPx = currentOffset,
                                    velocityPxPerSec = velocityY,
                                    thresholdPx = dismissThresholdPx,
                                    flingVelocityPxPerSec = flingVelocityPx,
                                )
                            ) {
                                dismissing = true
                                val direction = if (currentOffset != 0f) {
                                    sign(currentOffset)
                                } else if (velocityY != 0f) {
                                    sign(velocityY)
                                } else {
                                    1f
                                }
                                scope.launch {
                                    dragOffsetY.animateTo(
                                        targetValue = direction * containerHeightPx * 0.65f,
                                        animationSpec = motion.fastSpatialSpec(),
                                    )
                                    currentOnDismiss()
                                }
                            } else {
                                scope.launch {
                                    dragOffsetY.animateTo(0f, motion.defaultSpatialSpec())
                                }
                            }
                        }
                    }
                },
        ) {
            HorizontalPager(
                state = pagerState,
                key = { pageIndex -> request.items[pageIndex].key },
                pageSpacing = 16.dp,
                userScrollEnabled = request.items.size > 1 && !activePageZoomed,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize(),
            ) { pageIndex ->
                val item = request.items[pageIndex]
                val isCurrentPage = pagerState.currentPage == pageIndex
                MediaViewerPage(
                    threadId = request.threadId,
                    messageId = item.messageId,
                    media = item.media,
                    isActivePage = isCurrentPage,
                    chromeVisible = chromeVisible,
                    chromeAlpha = chromeAlpha,
                    loadMedia = loadMedia,
                    voicePlayer = voicePlayer,
                    onToggleChrome = { chromeVisible = !chromeVisible },
                    onSetChromeVisible = { chromeVisible = it },
                    onZoomedChange = { zoomed ->
                        if (isCurrentPage) activePageZoomed = zoomed
                    },
                    onReadyFile = { file ->
                        if (file != null) {
                            readyFiles[item.key] = file
                        } else {
                            readyFiles.remove(item.key)
                        }
                    },
                )
            }
        }

        // Top floating expressive header (Close, sender/time/type metadata, Share / Open in IG).
        AnimatedVisibility(
            visible = chromeVisible,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .graphicsLayer { alpha = chromeAlpha() },
            enter = fadeIn(motion.fastEffectsSpec()) +
                slideInVertically(motion.fastSpatialSpec()) { -it / 2 },
            exit = fadeOut(motion.fastEffectsSpec()) +
                slideOutVertically(motion.fastSpatialSpec()) { -it / 2 },
            label = "viewerTopBar",
        ) {
            ViewerTopBar(
                senderName = currentItem.senderName,
                timestamp = currentItem.timestamp,
                media = currentItem.media,
                readyFile = currentReadyFile,
                pageIndex = pagerState.currentPage,
                pageCount = request.items.size,
                onClose = onDismiss,
                onShare = { file -> shareMediaFile(context, file, currentItem.media) },
            )
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ViewerTopBar(
    senderName: String,
    timestamp: String,
    media: MessageMedia,
    readyFile: File?,
    pageIndex: Int,
    pageCount: Int,
    onClose: () -> Unit,
    onShare: (File) -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val shareUrl = media.shareUrl
    val canOpenExternal = media.isSharedMedia && isOpenableLink(shareUrl)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.72f),
                        Color.Black.copy(alpha = 0.28f),
                        Color.Transparent,
                    ),
                ),
            )
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                ),
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val topBarButtonShapes = IconButtonShapes(
                shape = CircleShape,
                pressedShape = RoundedCornerShape(14.dp),
            )
            FilledTonalIconButton(
                onClick = onClose,
                shapes = topBarButtonShapes,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.chat_media_close),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                if (senderName.isNotBlank()) {
                    Text(
                        text = senderName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (timestamp.isNotBlank()) {
                        Text(
                            text = timestamp,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                        )
                    }
                    if (pageCount > 1) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.42f),
                            contentColor = Color.White,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.media_viewer_page_indicator,
                                    pageIndex + 1,
                                    pageCount,
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                    val badge = when {
                        media.isReel -> stringResource(R.string.chat_reel_badge)
                        media.isPost -> stringResource(R.string.chat_post_badge)
                        media.isStory -> stringResource(R.string.chat_story_badge)
                        media.type == "gif" -> stringResource(R.string.media_viewer_gif_badge)
                        else -> null
                    }
                    if (badge != null) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            if (canOpenExternal) {
                if (readyFile != null) {
                    FilledTonalIconButton(
                        onClick = {
                            runCatching { uriHandler.openUri(shareUrl) }
                                .onFailure {
                                    Toast.makeText(
                                        context,
                                        R.string.chat_link_error,
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                        },
                        shapes = topBarButtonShapes,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.media_viewer_open_instagram),
                        )
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
            }

            if (readyFile != null) {
                FilledTonalIconButton(
                    onClick = { onShare(readyFile) },
                    shapes = topBarButtonShapes,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.media_viewer_share),
                    )
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MediaViewerPage(
    threadId: String,
    messageId: String,
    media: MessageMedia,
    isActivePage: Boolean,
    chromeVisible: Boolean,
    chromeAlpha: () -> Float,
    loadMedia: MediaLoader?,
    voicePlayer: VoicePlayer,
    onToggleChrome: () -> Unit,
    onSetChromeVisible: (Boolean) -> Unit,
    onZoomedChange: (Boolean) -> Unit,
    onReadyFile: (File?) -> Unit,
) {
    var retryToken by remember(messageId, media.partIndex) { mutableIntStateOf(0) }
    var savedFilePath by rememberSaveable(messageId, media.partIndex) {
        mutableStateOf<String?>(null)
    }
    var savedFileIsImage by rememberSaveable(messageId, media.partIndex) {
        mutableStateOf(false)
    }
    var state by remember(messageId, media.partIndex) {
        mutableStateOf<ViewerLoadState>(
            savedFilePath?.let { ViewerLoadState.Ready(File(it), savedFileIsImage) }
                ?: ViewerLoadState.Loading,
        )
    }

    val loadingKey = if (media.isSharedMedia) isActivePage else true
    LaunchedEffect(messageId, media.partIndex, retryToken, loadingKey) {
        val cachedPath = savedFilePath
        if (retryToken == 0 && cachedPath != null) {
            val cachedFile = File(cachedPath)
            val cached = withContext(Dispatchers.IO) {
                if (cachedFile.isFile) isImageMediaFile(cachedFile) else null
            }
            if (cached != null) {
                savedFileIsImage = cached
                state = ViewerLoadState.Ready(cachedFile, cached)
                return@LaunchedEffect
            }
            savedFilePath = null
        }
        // Defer shared-media resolution (reels, posts, stories) until the page
        // is actually active so an off-screen expired story or large reel in
        // HorizontalPager's prefetch window never blocks the tapped item.
        if (media.isSharedMedia && !isActivePage) {
            return@LaunchedEffect
        }
        state = ViewerLoadState.Loading
        onReadyFile(null)
        val loader = loadMedia
        if (loader == null) {
            state = ViewerLoadState.Failed
            return@LaunchedEffect
        }
        state = runCatching {
            val file = loader(threadId, messageId, media)
            val isImage = withContext(Dispatchers.IO) { isImageMediaFile(file) }
            file to isImage
        }.fold(
            onSuccess = { (file, isImage) ->
                savedFilePath = file.absolutePath
                savedFileIsImage = isImage
                ViewerLoadState.Ready(file, isImage)
            },
            onFailure = {
                savedFilePath = null
                savedFileIsImage = false
                ViewerLoadState.Failed
            },
        )
    }

    LaunchedEffect(state) {
        onReadyFile((state as? ViewerLoadState.Ready)?.file)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val current = state) {
            ViewerLoadState.Loading -> {
                MediaLoadingPlaceholder(media = media)
            }

            ViewerLoadState.Failed -> {
                MediaErrorCard(
                    message = stringResource(mediaErrorStringRes(media)),
                    onRetry = { retryToken++ },
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            is ViewerLoadState.Ready -> {
                if ((media.isVideo || media.isSharedMedia) && !current.isImage) {
                    if (!isActivePage) {
                        MediaLoadingPlaceholder(media = media)
                    } else {
                    ExpressiveVideoPlayer(
                        file = current.file,
                        media = media,
                        isActivePage = isActivePage,
                        chromeVisible = chromeVisible,
                        chromeAlpha = chromeAlpha,
                        voicePlayer = voicePlayer,
                        onToggleChrome = onToggleChrome,
                        onSetChromeVisible = onSetChromeVisible,
                    )
                    }
                } else {
                    ZoomableImagePage(
                        file = current.file,
                        media = media,
                        isActivePage = isActivePage,
                        onToggleChrome = onToggleChrome,
                        onZoomedChange = onZoomedChange,
                    )
                }
            }
        }
    }
}

private fun mediaErrorStringRes(media: MessageMedia): Int = when {
    media.isReel -> R.string.chat_reel_error
    media.isPost -> R.string.chat_post_error
    media.isStory -> R.string.chat_story_error
    else -> R.string.chat_media_error
}

@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MediaLoadingPlaceholder(media: MessageMedia) {
    val context = LocalContext.current
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        if (media.thumbnailUrl.isNotBlank()) {
            val thumbnailRequest = remember(context, media.thumbnailUrl) {
                ImageRequest.Builder(context)
                    .data(media.thumbnailUrl)
                    .crossfade(true)
                    .build()
            }
            SubcomposeAsyncImage(
                model = thumbnailRequest,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.45f),
            )
        }
        ContainedLoadingIndicator(modifier = Modifier.size(56.dp))
    }
}

@Composable
private fun MediaErrorCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .padding(horizontal = 24.dp)
            .widthIn(max = 320.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.BrokenImage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(34.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onRetry,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(text = stringResource(R.string.media_viewer_retry))
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ZoomableImagePage(
    file: File,
    media: MessageMedia,
    isActivePage: Boolean,
    onToggleChrome: () -> Unit,
    onZoomedChange: (Boolean) -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val scope = rememberCoroutineScope()
    val scale = remember(file) { Animatable(1f) }
    val offsetX = remember(file) { Animatable(0f) }
    val offsetY = remember(file) { Animatable(0f) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(isActivePage) {
        if (!isActivePage && scale.value != 1f) {
            scale.snapTo(1f)
            offsetX.snapTo(0f)
            offsetY.snapTo(0f)
        }
    }

    val latestOnZoomedChange by rememberUpdatedState(onZoomedChange)
    LaunchedEffect(scale) {
        snapshotFlow { !canSwipeToDismiss(scale.value) }
            .distinctUntilChanged()
            .collect { zoomed -> latestOnZoomedChange(zoomed) }
    }

    LaunchedEffect(viewportSize) {
        if (viewportSize.width > 0 && viewportSize.height > 0 && !canSwipeToDismiss(scale.value)) {
            val (clampedX, clampedY) = clampImagePan(
                offsetX = offsetX.value,
                offsetY = offsetY.value,
                scale = scale.value,
                viewportWidth = viewportSize.width.toFloat(),
                viewportHeight = viewportSize.height.toFloat(),
            )
            offsetX.snapTo(clampedX)
            offsetY.snapTo(clampedY)
        }
    }

    val contentDescription = media.altText.ifBlank {
        stringResource(R.string.chat_media_photo)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { viewportSize = it }
            .pointerInput(file) {
                detectTapGestures(
                    onTap = { onToggleChrome() },
                    onDoubleTap = { tap ->
                        val target = doubleTapZoomTarget(
                            currentScale = scale.value,
                            tapX = tap.x,
                            tapY = tap.y,
                            viewportWidth = viewportSize.width.toFloat(),
                            viewportHeight = viewportSize.height.toFloat(),
                        )
                        scope.launch {
                            launch { scale.animateTo(target.scale, motion.defaultSpatialSpec()) }
                            launch { offsetX.animateTo(target.offsetX, motion.defaultSpatialSpec()) }
                            launch { offsetY.animateTo(target.offsetY, motion.defaultSpatialSpec()) }
                        }
                    },
                )
            }
            .pointerInput(file) {
                // Only consume multi-touch pinch or zoomed panning so unzoomed
                // single-finger drags stay free for vertical dismiss and paging.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var hadPinch = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        val zoomChange = if (pressed.size >= 2) event.calculateZoom() else 1f
                        val panChange = event.calculatePan()
                        val zoomedIn = !canSwipeToDismiss(scale.value)

                        if (pressed.size >= 2 || zoomedIn) {
                            if (pressed.size >= 2) hadPinch = true
                            val nextScale = clampImageScale(scale.value * zoomChange)
                            val centroid = event.calculateCentroid(useCurrent = false)
                            val width = viewportSize.width.toFloat()
                            val height = viewportSize.height.toFloat()
                            val scaleFactor = if (scale.value > 0f) nextScale / scale.value else 1f
                            val rawX = if (pressed.size >= 2 && centroid != Offset.Unspecified) {
                                (offsetX.value + panChange.x) * scaleFactor +
                                    (width / 2f - centroid.x) * (scaleFactor - 1f)
                            } else {
                                offsetX.value + panChange.x
                            }
                            val rawY = if (pressed.size >= 2 && centroid != Offset.Unspecified) {
                                (offsetY.value + panChange.y) * scaleFactor +
                                    (height / 2f - centroid.y) * (scaleFactor - 1f)
                            } else {
                                offsetY.value + panChange.y
                            }
                            val (clampedX, clampedY) = clampImagePan(
                                offsetX = rawX,
                                offsetY = rawY,
                                scale = nextScale,
                                viewportWidth = width,
                                viewportHeight = height,
                            )
                            scope.launch {
                                scale.snapTo(nextScale)
                                offsetX.snapTo(clampedX)
                                offsetY.snapTo(clampedY)
                            }
                            event.changes.forEach { change ->
                                if (change.positionChange() != Offset.Zero) change.consume()
                            }
                        }
                    }
                    if (hadPinch && canSwipeToDismiss(scale.value)) {
                        scope.launch {
                            launch { scale.animateTo(1f, motion.fastSpatialSpec()) }
                            launch { offsetX.animateTo(0f, motion.fastSpatialSpec()) }
                            launch { offsetY.animateTo(0f, motion.fastSpatialSpec()) }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val imageContext = LocalContext.current
        val imageRequest = remember(imageContext, file) {
            ImageRequest.Builder(imageContext)
                .data(file)
                .crossfade(true)
                .build()
        }
        SubcomposeAsyncImage(
            model = imageRequest,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    translationX = offsetX.value
                    translationY = offsetY.value
                },
            loading = {},
            error = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.chat_media_error),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            },
        )
    }
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ExpressiveVideoPlayer(
    file: File,
    media: MessageMedia,
    isActivePage: Boolean,
    chromeVisible: Boolean,
    chromeAlpha: () -> Float,
    voicePlayer: VoicePlayer,
    onToggleChrome: () -> Unit,
    onSetChromeVisible: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val motion = MaterialTheme.motionScheme
    val isGif = media.type == "gif"
    val loop = isGif || media.isReel

    var preferSoftwareDecoder by rememberSaveable(file.absolutePath) { mutableStateOf(false) }
    var resumePositionMs by rememberSaveable(file.absolutePath) { mutableLongStateOf(0L) }
    var savedPlayWhenReady by rememberSaveable(file.absolutePath) { mutableStateOf(true) }
    var savedMuted by rememberSaveable(file.absolutePath) { mutableStateOf(isGif) }
    var savedPlaybackSpeed by rememberSaveable(file.absolutePath) { mutableFloatStateOf(1f) }
    val exoPlayer = remember(file, preferSoftwareDecoder) {
        createExoPlayer(
            context = context,
            preferSoftwareDecoder = preferSoftwareDecoder,
            audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            handleAudioFocus = !isGif,
        ).apply {
            repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            if (isGif || savedMuted) mute()
            if (savedPlaybackSpeed != 1f) setPlaybackSpeed(savedPlaybackSpeed)
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            if (resumePositionMs > 0L) seekTo(resumePositionMs)
            playWhenReady = isActivePage && savedPlayWhenReady
            prepare()
        }
    }

    var isBuffering by remember(exoPlayer) { mutableStateOf(true) }
    var isEnded by remember(exoPlayer) { mutableStateOf(false) }
    var playbackError by remember(exoPlayer) { mutableStateOf(false) }
    var isScrubbing by remember(exoPlayer) { mutableStateOf(false) }
    var scrubPositionMs by remember(exoPlayer) { mutableStateOf<Long?>(null) }
    var interactionTick by remember(exoPlayer) { mutableIntStateOf(0) }
    var seekFeedback by remember(exoPlayer) { mutableStateOf<SeekFeedback?>(null) }

    val latestIsActivePage by rememberUpdatedState(isActivePage)
    val latestContext by rememberUpdatedState(context)
    var ignorePlayWhenReadyChange by remember(exoPlayer) { mutableStateOf(false) }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                isEnded = playbackState == Player.STATE_ENDED
                if (playbackState == Player.STATE_READY) playbackError = false
                if (playbackState == Player.STATE_ENDED && latestIsActivePage) {
                    onSetChromeVisible(true)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying && !isGif && exoPlayer.volume > 0f) {
                    voicePlayer.pause()
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!ignorePlayWhenReadyChange && latestIsActivePage) {
                    savedPlayWhenReady = playWhenReady
                    resumePositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                if (latestIsActivePage) {
                    resumePositionMs = newPosition.positionMs.coerceAtLeast(0L)
                }
            }

            override fun onVolumeChanged(volume: Float) {
                if (!isGif) {
                    savedMuted = volume == 0f
                }
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                savedPlaybackSpeed = playbackParameters.speed
            }

            override fun onPlayerError(error: PlaybackException) {
                if (!preferSoftwareDecoder && error.isDecoderFailure()) {
                    resumePositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    preferSoftwareDecoder = true
                    return
                }
                playbackError = true
                isBuffering = false
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            if (latestIsActivePage) {
                resumePositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer, isActivePage) {
        ignorePlayWhenReadyChange = true
        try {
            if (isActivePage) {
                exoPlayer.playWhenReady = savedPlayWhenReady
            } else {
                exoPlayer.playWhenReady = false
                exoPlayer.pause()
            }
        } finally {
            ignorePlayWhenReadyChange = false
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                val changingConfigs = latestContext.findActivity()?.isChangingConfigurations == true
                val wasPlaying = exoPlayer.playWhenReady
                if (latestIsActivePage) {
                    resumePositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                }
                ignorePlayWhenReadyChange = true
                try {
                    exoPlayer.pause()
                } finally {
                    ignorePlayWhenReadyChange = false
                }
                if (latestIsActivePage) {
                    savedPlayWhenReady = resolveVideoPlayWhenReadyOnStop(
                        isChangingConfigurations = changingConfigs,
                        wasPlaying = wasPlaying,
                    )
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val playPauseState = rememberPlayPauseButtonState(exoPlayer)
    val muteState = rememberMuteButtonState(exoPlayer)
    val speedState = rememberPlaybackSpeedState(exoPlayer)
    val progressState = rememberProgressStateWithTickInterval(exoPlayer, tickIntervalMs = 100L)

    val isPlaying = !playPauseState.showPlay
    val durationMs = when {
        progressState.durationMs != C.TIME_UNSET && progressState.durationMs > 0L ->
            progressState.durationMs
        media.durationMs > 0 -> media.durationMs.toLong()
        else -> 0L
    }
    val positionProvider: () -> Long = {
        progressState.currentPositionMs.coerceIn(0L, durationMs.coerceAtLeast(1L))
    }

    // Auto-hide controls during steady playback; stay pinned when paused, buffering, or scrubbing.
    LaunchedEffect(
        isActivePage,
        chromeVisible,
        isPlaying,
        isScrubbing,
        isBuffering,
        interactionTick,
    ) {
        if (
            isActivePage &&
            shouldAutoHidePlayerChrome(
                chromeVisible = chromeVisible,
                isVideo = true,
                isPlaying = isPlaying,
                isScrubbing = isScrubbing,
                isBuffering = isBuffering,
            )
        ) {
            delay(CONTROLS_AUTO_HIDE_MS.milliseconds)
            onSetChromeVisible(false)
        }
    }

    LaunchedEffect(seekFeedback) {
        if (seekFeedback != null) {
            delay(650.milliseconds)
            seekFeedback = null
        }
    }

    fun seekBy(deltaMs: Long) {
        if (durationMs <= 0L) return
        val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, durationMs)
        exoPlayer.seekTo(target)
        haptic.segmentTick()
        interactionTick++
        seekFeedback = SeekFeedback(forward = deltaMs > 0L, token = interactionTick)
    }

    val keepScreenOn = shouldKeepMediaScreenOn(
        isActivePage = isActivePage,
        isPlaying = isPlaying,
        isEnded = isEnded,
        playbackError = playbackError,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(exoPlayer, isGif, durationMs) {
                detectTapGestures(
                    onTap = {
                        interactionTick++
                        onToggleChrome()
                    },
                    onDoubleTap = { tap ->
                        if (isGif || durationMs <= 0L) {
                            playPauseState.onClick()
                            haptic.toggle(playPauseState.showPlay)
                            return@detectTapGestures
                        }
                        val third = size.width / 3f
                        when {
                            tap.x < third -> seekBy(-SEEK_STEP_MS)
                            tap.x > third * 2f -> seekBy(SEEK_STEP_MS)
                            else -> {
                                playPauseState.onClick()
                                haptic.toggle(playPauseState.showPlay)
                                interactionTick++
                            }
                        }
                    },
                )
            }
            .then(if (keepScreenOn) Modifier.keepScreenOn() else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        ContentFrame(
            player = exoPlayer,
            modifier = Modifier.fillMaxSize(),
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
            contentScale = ContentScale.Fit,
            shutter = { MediaLoadingPlaceholder(media = media) },
        )

        if (isBuffering && !playbackError) {
            ContainedLoadingIndicator(modifier = Modifier.size(56.dp))
        }

        if (playbackError) {
            MediaErrorCard(
                message = stringResource(mediaErrorStringRes(media)),
                onRetry = {
                    playbackError = false
                    isBuffering = true
                    exoPlayer.prepare()
                    exoPlayer.play()
                },
            )
        }

        // Double-tap seek feedback pill; each seek token replays the entrance.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = 28.dp),
            contentAlignment = if (seekFeedback?.forward == true) {
                Alignment.CenterEnd
            } else {
                Alignment.CenterStart
            },
        ) {
            AnimatedContent(
                targetState = seekFeedback,
                transitionSpec = {
                    (fadeIn(motion.fastEffectsSpec()) +
                        scaleIn(initialScale = 0.8f, animationSpec = motion.fastSpatialSpec())) togetherWith
                        (fadeOut(motion.fastEffectsSpec()) +
                            scaleOut(targetScale = 0.85f, animationSpec = motion.fastSpatialSpec()))
                },
                label = "videoSeekFeedback",
            ) { feedback ->
                if (feedback != null) {
                    val forward = feedback.forward
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (forward) {
                                    Icons.Rounded.Forward5
                                } else {
                                    Icons.Rounded.Replay5
                                },
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = if (forward) "+5s" else "-5s",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }

        // Bottom expressive transport dock.
        AnimatedVisibility(
            visible = chromeVisible && !playbackError,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer { alpha = chromeAlpha() },
            enter = fadeIn(motion.fastEffectsSpec()) +
                slideInVertically(motion.defaultSpatialSpec()) { it / 2 },
            exit = fadeOut(motion.fastEffectsSpec()) +
                slideOutVertically(motion.fastSpatialSpec()) { it / 2 },
            label = "viewerVideoControls",
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.45f),
                                Color.Black.copy(alpha = 0.78f),
                            ),
                        ),
                    )
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                        ),
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isGif) {
                    GifTransportPill(
                        isPlaying = isPlaying,
                        onTogglePlay = {
                            haptic.toggle(!isPlaying)
                            playPauseState.onClick()
                            interactionTick++
                        },
                    )
                } else {
                    VideoTransportDock(
                        isPlaying = isPlaying,
                        isEnded = isEnded,
                        isMuted = muteState.showMuted,
                        playbackSpeed = speedState.playbackSpeed,
                        positionMs = positionProvider,
                        durationMs = durationMs,
                        onTogglePlay = {
                            if (isEnded) {
                                exoPlayer.seekTo(0L)
                                exoPlayer.play()
                                haptic.toggle(true)
                            } else {
                                haptic.toggle(!isPlaying)
                                playPauseState.onClick()
                            }
                            interactionTick++
                        },
                        onSeekBack = { seekBy(-SEEK_STEP_MS) },
                        onSeekForward = { seekBy(SEEK_STEP_MS) },
                        onToggleMute = {
                            val nextMuted = !muteState.showMuted
                            haptic.toggle(!nextMuted)
                            muteState.onClick()
                            if (!nextMuted && isPlaying) voicePlayer.pause()
                            interactionTick++
                        },
                        onCycleSpeed = {
                            val next = nextPlaybackSpeed(
                                speedState.playbackSpeed,
                                VideoPlaybackSpeeds,
                            )
                            speedState.updatePlaybackSpeed(next)
                            haptic.segmentTick()
                            interactionTick++
                        },
                        onScrubStart = {
                            isScrubbing = true
                            interactionTick++
                        },
                        onScrubFinish = { targetMs ->
                            exoPlayer.seekTo(targetMs.coerceIn(0L, durationMs.coerceAtLeast(0L)))
                            isScrubbing = false
                            interactionTick++
                        },
                    )
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GifTransportPill(
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
) {
    Box(
        modifier = Modifier.pointerInput(Unit) {
            // Keep vertical drags on the control from pulling the media into dismiss.
            detectVerticalDragGestures { change, _ -> change.consume() }
        },
        contentAlignment = Alignment.Center,
    ) {
        MorphingPlayPauseButton(
            isPlaying = isPlaying,
            isEnded = false,
            onClick = onTogglePlay,
            size = 56.dp,
        )
    }
}

@Composable
private fun VideoPositionLabel(
    positionMs: () -> Long,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
) {
    val text by remember {
        derivedStateOf { formatMediaDuration(positionMs().toInt()) }
    }
    Text(
        text = text,
        style = style,
        color = color,
    )
}

@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun VideoTransportDock(
    isPlaying: Boolean,
    isEnded: Boolean,
    isMuted: Boolean,
    playbackSpeed: Float,
    positionMs: () -> Long,
    durationMs: Long,
    onTogglePlay: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onToggleMute: () -> Unit,
    onCycleSpeed: () -> Unit,
    onScrubStart: () -> Unit,
    onScrubFinish: (Long) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val motion = MaterialTheme.motionScheme
    val scrubberLabel = stringResource(R.string.media_viewer_scrubber)
    val sliderInteraction = remember { MutableInteractionSource() }
    val sliderState = remember { SliderState(value = 0f) }
    val scrubFraction = remember { mutableStateOf<Float?>(null) }
    val scrubActive = remember { BooleanArray(1) }
    var lastTickStep by remember { mutableIntStateOf(-1) }
    val displayPositionMs: () -> Long = {
        scrubFraction.value?.let { (it * durationMs).toLong() } ?: positionMs()
    }

    LaunchedEffect(durationMs, positionMs) {
        snapshotFlow {
            val total = durationMs
            if (total > 0L) {
                (positionMs().toFloat() / total.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
        }.collect { fraction ->
            if (!scrubActive[0]) sliderState.value = fraction
        }
    }

    val scope = rememberCoroutineScope()
    val rewindKick = remember { Animatable(0f) }
    val forwardKick = remember { Animatable(0f) }
    val rewindInteraction = remember { MutableInteractionSource() }
    val playInteraction = remember { MutableInteractionSource() }
    val forwardInteraction = remember { MutableInteractionSource() }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .pointerInput(Unit) {
                // Keep vertical drags on the scrubber and controls from triggering dismiss.
                detectVerticalDragGestures { change, _ -> change.consume() }
            },
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (durationMs > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    VideoPositionLabel(
                        positionMs = displayPositionMs,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Slider(
                        state = sliderState,
                        onValueChange = { fraction ->
                            if (!scrubActive[0]) {
                                scrubActive[0] = true
                                onScrubStart()
                            }
                            scrubFraction.value = fraction
                            sliderState.value = fraction
                            val step = scrubTickStep(fraction, steps = 24)
                            if (step != lastTickStep) {
                                lastTickStep = step
                                haptic.segmentFrequentTick()
                            }
                        },
                        onValueChangeFinished = {
                            scrubActive[0] = false
                            lastTickStep = -1
                            val target = (durationMs * sliderState.value.coerceIn(0f, 1f)).toLong()
                            scrubFraction.value = null
                            onScrubFinish(target)
                        },
                        interactionSource = sliderInteraction,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { contentDescription = scrubberLabel },
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                        ),
                    )
                    Text(
                        text = formatMediaDuration(durationMs.toInt()),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FilledTonalIconToggleButton(
                    checked = isMuted,
                    onCheckedChange = { onToggleMute() },
                    shapes = IconToggleButtonShapes(
                        shape = CircleShape,
                        pressedShape = RoundedCornerShape(10.dp),
                        checkedShape = RoundedCornerShape(14.dp),
                    ),
                    colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    modifier = Modifier.size(44.dp),
                ) {
                    AnimatedContent(
                        targetState = isMuted,
                        transitionSpec = {
                            (scaleIn(initialScale = 0.7f, animationSpec = motion.fastSpatialSpec()) +
                                fadeIn(motion.fastEffectsSpec()))
                                .togetherWith(
                                    scaleOut(targetScale = 0.7f, animationSpec = motion.fastSpatialSpec()) +
                                        fadeOut(motion.fastEffectsSpec()),
                                )
                        },
                        label = "muteGlyph",
                    ) { muted ->
                        Icon(
                            imageVector = if (muted) {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            contentDescription = stringResource(
                                if (muted) R.string.media_viewer_unmute else R.string.media_viewer_mute,
                            ),
                        )
                    }
                }

                val seekButtonShapes = IconButtonShapes(
                    shape = CircleShape,
                    pressedShape = RoundedCornerShape(12.dp),
                )
                ButtonGroup(
                    overflowIndicator = {},
                    expandedRatio = 0.18f,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    customItem(
                        buttonGroupContent = {
                            FilledTonalIconButton(
                                onClick = {
                                    onSeekBack()
                                    scope.launch {
                                        rewindKick.snapTo(-28f)
                                        rewindKick.animateTo(0f, motion.fastSpatialSpec())
                                    }
                                },
                                shapes = seekButtonShapes,
                                enabled = durationMs > 0L,
                                interactionSource = rewindInteraction,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier
                                    .animateWidth(rewindInteraction, compressionLimit = 8.dp)
                                    .size(44.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay5,
                                    contentDescription = stringResource(R.string.media_viewer_seek_back),
                                    modifier = Modifier.graphicsLayer {
                                        rotationZ = rewindKick.value
                                    },
                                )
                            }
                        },
                        menuContent = {},
                    )

                    customItem(
                        buttonGroupContent = {
                            MorphingPlayPauseButton(
                                isPlaying = isPlaying,
                                isEnded = isEnded,
                                onClick = onTogglePlay,
                                size = 56.dp,
                                interactionSource = playInteraction,
                                modifier = Modifier.animateWidth(
                                    playInteraction,
                                    compressionLimit = 8.dp,
                                ),
                            )
                        },
                        menuContent = {},
                    )

                    customItem(
                        buttonGroupContent = {
                            FilledTonalIconButton(
                                onClick = {
                                    onSeekForward()
                                    scope.launch {
                                        forwardKick.snapTo(28f)
                                        forwardKick.animateTo(0f, motion.fastSpatialSpec())
                                    }
                                },
                                shapes = seekButtonShapes,
                                enabled = durationMs > 0L,
                                interactionSource = forwardInteraction,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier
                                    .animateWidth(forwardInteraction, compressionLimit = 8.dp)
                                    .size(44.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Forward5,
                                    contentDescription = stringResource(R.string.media_viewer_seek_forward),
                                    modifier = Modifier.graphicsLayer {
                                        rotationZ = forwardKick.value
                                    },
                                )
                            }
                        },
                        menuContent = {},
                    )
                }

                val speedLabel = formatPlaybackSpeed(playbackSpeed)
                val speedDescription = stringResource(R.string.media_viewer_speed, speedLabel)
                val speedActive = abs(playbackSpeed - 1f) > 0.01f
                ToggleButton(
                    checked = speedActive,
                    onCheckedChange = { onCycleSpeed() },
                    shapes = ToggleButtonShapes(
                        shape = CircleShape,
                        pressedShape = RoundedCornerShape(10.dp),
                        checkedShape = RoundedCornerShape(14.dp),
                    ),
                    colors = ToggleButtonDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .widthIn(min = 54.dp)
                        .semantics { contentDescription = speedDescription },
                ) {
                    AnimatedContent(
                        targetState = speedLabel,
                        transitionSpec = {
                            (scaleIn(initialScale = 0.8f, animationSpec = motion.fastSpatialSpec()) +
                                fadeIn(motion.fastEffectsSpec()))
                                .togetherWith(
                                    scaleOut(targetScale = 0.8f, animationSpec = motion.fastSpatialSpec()) +
                                        fadeOut(motion.fastEffectsSpec()),
                                )
                        },
                        label = "videoSpeedLabel",
                    ) { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MorphingPlayPauseButton(
    isPlaying: Boolean,
    isEnded: Boolean,
    onClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource? = null,
) {
    val motion = MaterialTheme.motionScheme
    val actionLabel = stringResource(
        when {
            isEnded -> R.string.media_viewer_replay
            isPlaying -> R.string.media_viewer_pause
            else -> R.string.media_viewer_play
        },
    )
    val iconState = when {
        isEnded -> PlayGlyphState.Replay
        isPlaying -> PlayGlyphState.Pause
        else -> PlayGlyphState.Play
    }

    FilledIconToggleButton(
        checked = isPlaying,
        onCheckedChange = { onClick() },
        shapes = IconToggleButtonShapes(
            shape = CircleShape,
            pressedShape = RoundedCornerShape(12.dp),
            checkedShape = RoundedCornerShape(18.dp),
        ),
        colors = IconButtonDefaults.filledIconToggleButtonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        interactionSource = interactionSource,
        modifier = modifier
            .size(size)
            .semantics { contentDescription = actionLabel },
    ) {
        AnimatedContent(
            targetState = iconState,
            transitionSpec = {
                (scaleIn(initialScale = 0.65f, animationSpec = motion.fastSpatialSpec()) +
                    fadeIn(motion.fastEffectsSpec()))
                    .togetherWith(
                        scaleOut(targetScale = 0.65f, animationSpec = motion.fastSpatialSpec()) +
                            fadeOut(motion.fastEffectsSpec()),
                    )
            },
            label = "videoPlayPauseGlyph",
        ) { glyph ->
            Icon(
                imageVector = when (glyph) {
                    PlayGlyphState.Play -> Icons.Rounded.PlayArrow
                    PlayGlyphState.Pause -> Icons.Rounded.Pause
                    PlayGlyphState.Replay -> Icons.Rounded.Replay
                },
                contentDescription = null,
                modifier = Modifier.size(if (size >= 52.dp) 30.dp else 24.dp),
            )
        }
    }
}

private enum class PlayGlyphState { Play, Pause, Replay }

private data class SeekFeedback(
    val forward: Boolean,
    val token: Int,
)

private sealed interface ViewerLoadState {
    data object Loading : ViewerLoadState
    data class Ready(val file: File, val isImage: Boolean) : ViewerLoadState
    data object Failed : ViewerLoadState
}

private fun shareMediaFile(
    context: Context,
    file: File,
    media: MessageMedia,
) {
    runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val mime = when {
            file.extension.equals("gif", ignoreCase = true) -> "image/gif"
            media.isSticker || file.extension.equals("webp", ignoreCase = true) -> "image/webp"
            media.isVideo -> "video/mp4"
            else -> "image/*"
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, context.getString(R.string.media_viewer_share)),
        )
    }.onFailure {
        Toast.makeText(context, R.string.media_viewer_share_error, Toast.LENGTH_SHORT).show()
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal val ViewerBackdropColor = Color(0xFF0A0C10)
private const val CONTROLS_AUTO_HIDE_MS = 3_000L
private const val SEEK_STEP_MS = 5_000L

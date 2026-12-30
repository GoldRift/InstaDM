package com.goldrift.instadm.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * State-driven screen transition with predictive back. Mirrors NavHost's
 * gesture seeking so non-NavHost screens animate like routes.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun <T : Any> PredictiveBackAnimatedContent(
    state: T,
    backState: T,
    depth: (T) -> Int,
    canGoBack: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    preserveState: Boolean = false,
    content: @Composable (T) -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val navigationState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = navigationState,
        isBackEnabled = canGoBack,
        onBackCompleted = onBack,
    )
    val inPredictiveBack =
        navigationState.transitionState is NavigationEventTransitionState.InProgress
    val backEnabled = rememberUpdatedState(canGoBack)
    val transitionState = remember { SeekableTransitionState(state) }
    val transition = rememberTransition(transitionState, label = "predictiveBackAnimatedContent")
    LaunchedEffect(navigationState, backState) {
        snapshotFlow {
            (navigationState.transitionState as? NavigationEventTransitionState.InProgress)
                ?.latestEvent?.progress?.coerceIn(0f, 1f) ?: 0f
        }
            .distinctUntilChanged()
            .collectLatest { progress ->
                if (backEnabled.value) {
                    transitionState.seekTo(progress, backState)
                }
            }
    }
    LaunchedEffect(state, inPredictiveBack) {
        if (inPredictiveBack) return@LaunchedEffect
        if (transitionState.currentState != state) {
            transitionState.animateTo(state)
        } else if (transitionState.fraction != 0f) {
            val totalDuration = transition.totalDurationNanos / 1_000_000
            val startFraction = transitionState.fraction
            if (startFraction <= 0f) {
                transitionState.snapTo(state)
            } else {
                val durationMs = (startFraction * totalDuration).toInt().coerceAtLeast(1)
                val startNanos = withFrameNanos { it }
                while (true) {
                    val frameNanos = withFrameNanos { it }
                    val elapsedMs = (frameNanos - startNanos) / 1_000_000f
                    val fraction = (elapsedMs / durationMs).coerceIn(0f, 1f)
                    if (fraction >= 1f) {
                        transitionState.snapTo(state)
                        break
                    }
                    val eased = 1f - FastOutSlowInEasing.transform(fraction)
                    transitionState.seekTo(startFraction * eased, backState)
                }
            }
        }
    }

    val saveableStateHolder = rememberSaveableStateHolder()
    transition.AnimatedContent(
        modifier = modifier,
        transitionSpec = {
            val backward = inPredictiveBack || depth(targetState) < depth(initialState)
            if (backward) {
                ContentTransform(
                    targetContentEnter = fadeIn(motion.fastEffectsSpec<Float>()) +
                        slideInHorizontally(motion.fastSpatialSpec<IntOffset>()) { -it / 10 },
                    initialContentExit = fadeOut(motion.fastEffectsSpec<Float>()) +
                        slideOutHorizontally(motion.fastSpatialSpec<IntOffset>()) { it / 10 },
                    targetContentZIndex = -1f,
                )
            } else {
                ContentTransform(
                    targetContentEnter = fadeIn(motion.defaultEffectsSpec<Float>()) +
                        slideInHorizontally(motion.defaultSpatialSpec<IntOffset>()) { it / 10 },
                    initialContentExit = fadeOut(motion.fastEffectsSpec<Float>()) +
                        slideOutHorizontally(motion.fastSpatialSpec<IntOffset>()) { -it / 10 },
                    targetContentZIndex = 1f,
                )
            }
        },
    ) { target ->
        if (preserveState) {
            saveableStateHolder.SaveableStateProvider(target.toString()) {
                content(target)
            }
        } else {
            content(target)
        }
    }
}

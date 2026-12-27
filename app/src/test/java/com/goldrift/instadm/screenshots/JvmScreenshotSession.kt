package com.goldrift.instadm.screenshots

import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.goldrift.instadm.MainActivity
import com.goldrift.instadm.screenshots.fixtures.FixtureApplication
import java.io.File
import java.time.Duration
import org.robolectric.Shadows.shadowOf

internal class JvmScreenshotSession(
    private val rule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>,
    private val outputDir: String,
) {
    private val app: FixtureApplication
        get() = rule.activity.application as FixtureApplication

    fun reset() {
        awaitText("Maya Chen", 30_000)
        settle(700)
    }

    fun fixtureApplication(): FixtureApplication = app

    fun awaitText(text: String, timeoutMs: Long = 15_000) {
        awaitCondition("text '$text'", timeoutMs) {
            rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    fun awaitDescription(description: String, timeoutMs: Long = 15_000) {
        awaitCondition("description '$description'", timeoutMs) {
            rule.onAllNodesWithContentDescription(description)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    fun awaitGone(text: String, timeoutMs: Long = 10_000) {
        awaitCondition("text '$text' to disappear", timeoutMs) {
            rule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun awaitCondition(label: String, timeoutMs: Long, condition: () -> Boolean) {
        val deadline = System.nanoTime() + timeoutMs * 1_000_000
        while (System.nanoTime() < deadline) {
            rule.waitForIdle()
            if (condition()) return
            pump(32)
            Thread.sleep(4)
        }
        rule.waitForIdle()
        check(condition()) { "Timed out waiting for $label" }
    }

    fun tapBack() {
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()
    }

    fun tap(text: String) {
        awaitText(text)
        rule.onNodeWithText(text).performClick()
        rule.waitForIdle()
    }

    /** Taps an inbox row by title; tray labels reuse names like "Maya Chen", so match within the row. */
    fun tapConversation(title: String) {
        awaitCondition("conversation '$title'", 15_000) { conversationRow(title) >= 0 }
        rule.onAllNodesWithTag("conversation_row")[conversationRow(title)].performClick()
        rule.waitForIdle()
    }

    private fun conversationRow(title: String): Int {
        val wanted = title.replace("\uFE0F", "")
        return rule.onAllNodesWithTag("conversation_row").fetchSemanticsNodes().indexOfFirst { node ->
            node.config.getOrNull(SemanticsProperties.Text)
                ?.any { it.text.replace("\uFE0F", "") == wanted } == true
        }
    }

    fun node(text: String): SemanticsNodeInteraction = rule.onNodeWithText(text)

    /** Clicks the center of the node carrying this on-click label (e.g. the chat header). */
    fun tapOnClickLabel(label: String) {
        fun find(node: SemanticsNode): SemanticsNode? =
            if (node.config.getOrNull(SemanticsActions.OnClick)?.label == label) {
                node
            } else {
                node.children.firstNotNullOfOrNull(::find)
            }
        awaitCondition("click label '$label'", 15_000) {
            find(rule.onRoot().fetchSemanticsNode()) != null
        }
        val center = find(rule.onRoot().fetchSemanticsNode())!!.boundsInRoot.center
        rule.onRoot().performTouchInput { click(center) }
        rule.waitForIdle()
    }

    /** Scrolls the transcript so the message with this id sits at the newest edge. */
    fun scrollTranscriptToMessage(id: String) {
        rule.onNodeWithTag("message_list").performScrollToKey(id)
        rule.waitForIdle()
    }

    fun nodeWithDescription(description: String): SemanticsNodeInteraction =
        rule.onNodeWithContentDescription(description)

    fun back() {
        Espresso.pressBack()
        rule.waitForIdle()
        pump(32)
    }

    /**
     * The media viewer opens with its controls hidden; one tap on the media
     * brings the close button and metadata back.
     */
    fun revealMediaControls() {
        rule.waitForIdle()
        rule.onRoot().performTouchInput { click(center) }
        rule.waitForIdle()
    }

    @OptIn(ExperimentalRoborazziApi::class)
    fun capture(name: String, settleMillis: Long = 450) {
        settle(settleMillis)
        // Coil's crossfade starts its clock on the first draw and uses uptimeMillis,
        // so prime a throwaway draw and let the clock pass before the real capture.
        val warmup = File.createTempFile("roborazzi-warmup", ".png")
        try {
            captureScreenRoboImage(warmup.absolutePath)
            pump(300)
            captureScreenRoboImage("$outputDir/$name.png")
        } finally {
            warmup.delete()
        }
    }

    fun settle(millis: Long) {
        val deadline = System.nanoTime() + millis * 1_000_000
        while (System.nanoTime() < deadline) {
            pump(32)
            // Let Coil and Room worker threads finish before the next frame.
            Thread.sleep(8)
        }
        pump(32)
    }

    private fun pump(millis: Long) {
        rule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))
        rule.mainClock.advanceTimeBy(millis)
        rule.waitForIdle()
    }
}

package com.goldrift.instadm

import android.content.ClipDescription
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.goldrift.instadm.screenshots.JvmScreenshotSession
import com.goldrift.instadm.screenshots.fixtures.FixtureApplication
import java.io.File
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    sdk = [36],
    qualifiers = "w411dp-h914dp-420dpi",
    application = FixtureApplication::class,
)
class ChatKeyboardContentTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun composerAcceptsAndConsumesAKeyboardGif() {
        val session = JvmScreenshotSession(compose, "unused")
        session.awaitText("Maya Chen", 30_000)
        compose.onNodeWithText("Maya Chen").performClick()
        val deadline = System.nanoTime() + 30_000_000_000L
        while (compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty()) {
            check(System.nanoTime() < deadline) { "Timed out waiting for chat composer" }
            session.settle(100)
        }
        compose.onNode(hasSetTextAction()).performClick()
        session.settle(300)

        var editorInfo: EditorInfo? = null
        var connection: InputConnection? = null
        compose.activity.runOnUiThread {
            val info = EditorInfo()
            editorInfo = info
            connection = compose.activity.window.decorView
                .findFocus()
                ?.onCreateInputConnection(info)
        }

        val info = editorInfo
        val input = connection
        assertNotNull(info)
        assertNotNull(input)
        assertTrue(EditorInfoCompat.getContentMimeTypes(info!!).contains("image/*"))

        val context = compose.activity
        val directory = File(context.cacheDir, "outgoing").apply { mkdirs() }
        val file = File(directory, "keyboard-test.gif").apply {
            writeBytes(
                byteArrayOf(
                    0x47, 0x49, 0x46, 0x38, 0x39, 0x61, 0x01, 0x00,
                    0x01, 0x00, 0x80.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00,
                    0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x21,
                    0xF9.toByte(), 0x04, 0x01, 0x00, 0x00, 0x00, 0x00,
                    0x2C, 0x00, 0x00, 0x00, 0x00, 0x01, 0x00, 0x01,
                    0x00, 0x00, 0x02, 0x02, 0x44, 0x01, 0x00, 0x3B,
                ),
            )
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val content = InputContentInfoCompat(
            uri,
            ClipDescription("keyboard gif", arrayOf("image/gif")),
            null,
        )

        assertTrue(
            InputConnectionCompat.commitContent(
                input!!,
                info!!,
                content,
                InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,
                null,
            ),
        )
    }
}

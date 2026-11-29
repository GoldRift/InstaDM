package com.goldrift.instadm

import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.goldrift.instadm.data.MessageEditEntry
import com.goldrift.instadm.ui.chat.ChatMessage
import com.goldrift.instadm.ui.chat.ChatScreen
import com.goldrift.instadm.ui.chat.Contact
import com.goldrift.instadm.ui.chat.Conversation
import com.goldrift.instadm.ui.chat.MessageSender
import com.goldrift.instadm.ui.chat.VoicePlayer
import com.goldrift.instadm.ui.theme.InstaDMTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EditHistoryUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun editHistoryIsHiddenUntilEditedButtonIsPressed() {
        val now = 1_700_000_120_000L
        val conversation = Conversation(
            id = "t1",
            contact = Contact(id = "t1", name = "Maya Chen", initials = "MC"),
            messages = listOf(
                ChatMessage(
                    id = "mid.1",
                    text = "meet at 8",
                    sender = MessageSender.Them,
                    timestamp = "10:00 AM",
                    timestampMs = now - 120_000L,
                    kind = "text",
                    editedAt = now,
                    editHistory = listOf(
                        MessageEditEntry("meet at 7", now - 120_000L),
                        MessageEditEntry("meet at 7:30", now - 60_000L),
                    ),
                ),
            ),
            messagesLoaded = true,
        )

        compose.setContent {
            InstaDMTheme(dynamicColor = false) {
                val context = LocalContext.current
                val voicePlayer = remember { VoicePlayer(context) }
                ChatScreen(
                    conversation = conversation,
                    onBack = {},
                    onSend = { _, _, _ -> },
                    voicePlayer = voicePlayer,
                )
            }
        }

        compose.onNodeWithText("meet at 8").assertIsDisplayed()
        compose.onNodeWithText("meet at 7").assertDoesNotExist()
        compose.onNodeWithText("meet at 7:30").assertDoesNotExist()

        compose.onNodeWithText("Edited").performClick()

        compose.onNodeWithText("Edit history").assertIsDisplayed()
        compose.onNodeWithText("Current").assertIsDisplayed()
        compose.onNodeWithText("Original").assertIsDisplayed()
        compose.onNodeWithText("meet at 7:30").assertIsDisplayed()
        compose.onNodeWithText("meet at 7").assertIsDisplayed()
    }
}

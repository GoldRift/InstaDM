package com.goldrift.instadm.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.emoji2.emojipicker.EmojiPickerView

/**
 * The platform emoji picker inside a modal bottom sheet. Chat opens it to pick
 * a reaction, and settings reuses it to pick the double-tap emoji.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmojiPickerDialog(
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    title: String? = null,
) {
    val currentOnPick by rememberUpdatedState(onPick)
    val pickerHeight = (LocalConfiguration.current.screenHeightDp * 0.5f)
        .coerceIn(260f, 420f)
        .dp
    AppBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (title != null) {
                SheetHeader(title = title)
            }
            AndroidView(
                factory = { context ->
                    EmojiPickerView(context).apply {
                        setOnEmojiPickedListener { item -> currentOnPick(item.emoji) }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(pickerHeight),
            )
        }
    }
}

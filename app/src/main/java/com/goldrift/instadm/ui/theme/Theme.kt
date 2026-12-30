package com.goldrift.instadm.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/** Whether the active [InstaDMTheme] is rendering in dark mode, including in-app overrides. */
val LocalDarkTheme = staticCompositionLocalOf { false }

/**
 * Dynamic color is on by default: on Android 12+ the OS generates the scheme
 * from the user's wallpaper, so the app shares the exact palette every other
 * Material app on the device is using. Previews and screenshots pass
 * `dynamicColor = false` to stay on the seeded fallback.
 */
@Composable
fun InstaDMTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = remember(context, darkTheme, dynamicColor) {
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }

            darkTheme -> DarkColorScheme
            else -> LightColorScheme
        }
    }
    val bubbleColors = remember(colorScheme, darkTheme) {
        messageBubbleColors(colorScheme, darkTheme)
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
    ) {
        CompositionLocalProvider(
            LocalDarkTheme provides darkTheme,
            LocalMessageBubbleColors provides bubbleColors,
            content = content,
        )
    }
}

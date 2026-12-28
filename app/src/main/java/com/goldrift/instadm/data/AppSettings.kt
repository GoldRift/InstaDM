package com.goldrift.instadm.data

/** Emoji a double tap sends unless the viewer picked another one. */
const val DEFAULT_DOUBLE_TAP_EMOJI = "❤️"

enum class ThemeMode(val storedValue: String) {
    System("system"),
    Light("light"),
    Dark("dark"),
    ;

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        System -> systemDark
        Light -> false
        Dark -> true
    }

    companion object {
        fun fromStored(value: String?): ThemeMode =
            entries.firstOrNull { it.storedValue == value } ?: System
    }
}

/**
 * How InstaDM syncs messages when the app is not on screen.
 * [Live] keeps a foreground service connected to DGW; [Periodic] uses
 * WorkManager to poll every 15+ minutes without a persistent notification.
 */
enum class BackgroundSyncMode(val storedValue: String) {
    Live("live"),
    Periodic("periodic"),
    ;

    companion object {
        fun fromStored(value: String?): BackgroundSyncMode =
            entries.firstOrNull { it.storedValue == value } ?: Live
    }
}

/**
 * Device-local preferences. They deliberately outlive the session and are not
 * stored in Room, whose tables are wiped on logout.
 */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = true,
    val doubleTapEmoji: String = DEFAULT_DOUBLE_TAP_EMOJI,
    val sendTypingIndicators: Boolean = true,
    val sendReadReceipts: Boolean = true,
    /** Reports active presence and shows others' online status while the app is open. */
    val showOnlineStatus: Boolean = true,
    val showNotificationPreviews: Boolean = true,
    val backgroundSyncMode: BackgroundSyncMode = BackgroundSyncMode.Live,
    /** Keeps a voice note playing when its chat closes, with a bar at the bottom. */
    val voiceBackgroundPlayback: Boolean = true,
    /** Checks the release manifest once a day while the app comes to the foreground. */
    val autoCheckUpdates: Boolean = true,
    /** Shows the notes tray in the inbox when true. */
    val notesEnabled: Boolean = true,
    /** Shows Instagram chat themes in chats when true. */
    val chatThemesEnabled: Boolean = true,
    /** The viewer accepted Meta transcription for voice notes (the first-use dialog). */
    val voiceTranscriptionConsent: Boolean = false,
)

/** A picked emoji may arrive with padding; an empty or malformed choice restores the default. */
fun normalizeDoubleTapEmoji(value: String): String {
    val trimmed = value.trim()
    return if (trimmed.isEmpty() || trimmed.length > 32) DEFAULT_DOUBLE_TAP_EMOJI else trimmed
}

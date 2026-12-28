package com.goldrift.instadm

import com.goldrift.instadm.data.AppSettings
import com.goldrift.instadm.data.BackgroundSyncMode
import com.goldrift.instadm.data.SettingsStore
import com.goldrift.instadm.data.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsStoreTest {
    @Test
    fun settersNormalizeAndPersist() {
        val writes = mutableListOf<AppSettings>()
        val store = SettingsStore(persist = { writes += it })

        store.setThemeMode(ThemeMode.Dark)
        store.setDoubleTapEmoji("  😂 ")
        store.setSendTypingIndicators(false)
        store.setShowOnlineStatus(false)
        store.setBackgroundSyncMode(BackgroundSyncMode.Periodic)

        assertEquals(ThemeMode.Dark, store.current.themeMode)
        assertEquals("😂", store.current.doubleTapEmoji)
        assertFalse(store.current.sendTypingIndicators)
        assertFalse(store.current.showOnlineStatus)
        assertEquals(BackgroundSyncMode.Periodic, store.current.backgroundSyncMode)
        assertEquals(5, writes.size)
        assertEquals(store.current, writes.last())
    }

    @Test
    fun settingTheSameValueDoesNotWriteAgain() {
        val writes = mutableListOf<AppSettings>()
        val store = SettingsStore(persist = { writes += it })

        store.setSendReadReceipts(true)
        store.setDynamicColor(true)
        store.setBackgroundSyncMode(BackgroundSyncMode.Live)

        assertTrue(writes.isEmpty())
    }

    @Test
    fun voiceBackgroundPlaybackDefaultsOnAndPersists() {
        val writes = mutableListOf<AppSettings>()
        val store = SettingsStore(persist = { writes += it })

        assertTrue(store.current.voiceBackgroundPlayback)

        store.setVoiceBackgroundPlayback(false)

        assertFalse(store.current.voiceBackgroundPlayback)
        assertEquals(listOf(store.current), writes)
    }

    @Test
    fun voiceTranscriptionConsentDefaultsOffAndPersists() {
        val writes = mutableListOf<AppSettings>()
        val store = SettingsStore(persist = { writes += it })

        assertFalse(store.current.voiceTranscriptionConsent)

        store.setVoiceTranscriptionConsent(true)

        assertTrue(store.current.voiceTranscriptionConsent)
        assertEquals(listOf(store.current), writes)
    }

    @Test
    fun chatThemesEnabledDefaultsOnAndPersists() {
        val writes = mutableListOf<AppSettings>()
        val store = SettingsStore(persist = { writes += it })

        assertTrue(store.current.chatThemesEnabled)

        store.setChatThemesEnabled(false)

        assertFalse(store.current.chatThemesEnabled)
        assertEquals(listOf(store.current), writes)
    }

    @Test
    fun resetRestoresDefaultsAndPersists() {
        val writes = mutableListOf<AppSettings>()
        val store = SettingsStore(
            initial = AppSettings(
                themeMode = ThemeMode.Light,
                sendTypingIndicators = false,
                backgroundSyncMode = BackgroundSyncMode.Periodic,
            ),
            persist = { writes += it },
        )

        store.reset()

        assertEquals(AppSettings(), store.current)
        assertEquals(listOf(AppSettings()), writes)
    }
}

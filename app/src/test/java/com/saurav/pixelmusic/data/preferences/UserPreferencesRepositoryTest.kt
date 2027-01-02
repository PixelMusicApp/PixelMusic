package com.saurav.pixelmusic.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files

class UserPreferencesRepositoryTest {

    @Test
    fun `clearPreferencesExceptKeys preserves initial setup completion`() = runTest {
        val tempDir = Files.createTempDirectory("user-preferences-repository-test")
        try {
            val repository = UserPreferencesRepository(
                dataStore = PreferenceDataStoreFactory.create(
                    scope = backgroundScope,
                    produceFile = { tempDir.resolve("settings.preferences_pb").toFile() }
                ),
                json = Json
            )

            repository.setInitialSetupDone(true)
            repository.setNavBarStyle("compact")

            repository.clearPreferencesExceptKeys(emptySet())

            assertTrue(repository.initialSetupDoneFlow.first())
            assertEquals(NavBarStyle.DEFAULT, repository.navBarStyleFlow.first())
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `importPreferencesFromBackup clearExisting preserves initial setup completion`() = runTest {
        val tempDir = Files.createTempDirectory("user-preferences-repository-test")
        try {
            val repository = UserPreferencesRepository(
                dataStore = PreferenceDataStoreFactory.create(
                    scope = backgroundScope,
                    produceFile = { tempDir.resolve("settings.preferences_pb").toFile() }
                ),
                json = Json
            )

            repository.setInitialSetupDone(true)
            repository.setNavBarStyle("compact")

            repository.importPreferencesFromBackup(
                entries = listOf(
                    PreferenceBackupEntry(
                        key = "nav_bar_style",
                        type = "string",
                        stringValue = "restored"
                    )
                ),
                clearExisting = true
            )

            assertTrue(repository.initialSetupDoneFlow.first())
            assertEquals("restored", repository.navBarStyleFlow.first())
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `navBarCornerRadiusFlow clamps values outside the supported UI range`() = runTest {
        val tempDir = Files.createTempDirectory("user-preferences-repository-test")
        try {
            val repository = UserPreferencesRepository(
                dataStore = PreferenceDataStoreFactory.create(
                    scope = backgroundScope,
                    produceFile = { tempDir.resolve("settings.preferences_pb").toFile() }
                ),
                json = Json
            )

            repository.setNavBarCornerRadius(-1)
            assertEquals(MIN_NAV_BAR_CORNER_RADIUS, repository.navBarCornerRadiusFlow.first())

            repository.setNavBarCornerRadius(999)
            assertEquals(MAX_NAV_BAR_CORNER_RADIUS, repository.navBarCornerRadiusFlow.first())

            repository.importPreferencesFromBackup(
                entries = listOf(
                    PreferenceBackupEntry(
                        key = "nav_bar_corner_radius",
                        type = "int",
                        intValue = -1
                    )
                ),
                clearExisting = false
            )
            assertEquals(MIN_NAV_BAR_CORNER_RADIUS, repository.navBarCornerRadiusFlow.first())
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `exportPreferencesForBackup excludes AI keys, proxy auth, and scrobble tokens and preserves them on restore`() = runTest {
        val tempDir = Files.createTempDirectory("user-preferences-repository-test")
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { tempDir.resolve("settings.preferences_pb").toFile() }
            )
            val repository = UserPreferencesRepository(dataStore = dataStore, json = Json)

            dataStore.edit { prefs ->
                prefs[stringPreferencesKey("gemini_api_key")] = "secret-gemini"
                prefs[stringPreferencesKey("openai_api_key")] = "secret-openai"
                prefs[stringPreferencesKey("network_proxy_username")] = "proxy-user"
                prefs[stringPreferencesKey("network_proxy_password")] = "proxy-pass"
                prefs[stringPreferencesKey("lastfm_session")] = "lastfm-sess"
                prefs[stringPreferencesKey("librefm_session")] = "librefm-sess"
                prefs[stringPreferencesKey("listenbrainz_token")] = "lb-token"
            }
            repository.setNavBarStyle("compact")

            val exportedKeys = repository.exportPreferencesForBackup().map { it.key }.toSet()
            assertTrue("nav_bar_style" in exportedKeys)
            assertFalse("gemini_api_key" in exportedKeys)
            assertFalse("openai_api_key" in exportedKeys)
            assertFalse("network_proxy_username" in exportedKeys)
            assertFalse("network_proxy_password" in exportedKeys)
            assertFalse("lastfm_session" in exportedKeys)
            assertFalse("librefm_session" in exportedKeys)
            assertFalse("listenbrainz_token" in exportedKeys)

            repository.importPreferencesFromBackup(
                entries = listOf(
                    PreferenceBackupEntry(key = "nav_bar_style", type = "string", stringValue = "restored"),
                    PreferenceBackupEntry(key = "gemini_api_key", type = "string", stringValue = "attacker-key")
                ),
                clearExisting = true
            )

            val afterRestore = dataStore.data.first()
            assertEquals("restored", repository.navBarStyleFlow.first())
            assertEquals("secret-gemini", afterRestore[stringPreferencesKey("gemini_api_key")])
            assertEquals("proxy-pass", afterRestore[stringPreferencesKey("network_proxy_password")])
            assertEquals("lb-token", afterRestore[stringPreferencesKey("listenbrainz_token")])
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }
}

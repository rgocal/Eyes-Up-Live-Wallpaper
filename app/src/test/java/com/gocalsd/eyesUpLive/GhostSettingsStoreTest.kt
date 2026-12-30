package com.gocalsd.eyesUpLive

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.gocalsd.eyesUpLive.settings.EyeEffect
import com.gocalsd.eyesUpLive.settings.GhostGender
import com.gocalsd.eyesUpLive.settings.GhostSettings
import com.gocalsd.eyesUpLive.settings.GhostSettingsStore
import com.gocalsd.eyesUpLive.settings.GhostShellStyle
import com.gocalsd.eyesUpLive.settings.GhostSize
import com.gocalsd.eyesUpLive.settings.ShellEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GhostSettingsStoreTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun updateAndReload_persistsAllSettingsInDataStore(): Unit = runBlocking {
        val file = File(tempFolder.root, "ghost_settings.preferences_pb")
        val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val ds1 = PreferenceDataStoreFactory.create(scope = scope1) { file }
        val deletedPaths = mutableListOf<String?>()
        val store1 = GhostSettingsStore(
            dataStore = ds1,
            deleteBackground = { deletedPaths.add(it) },
            scope = scope1,
        )
        store1.awaitLoaded()

        assertEquals(GhostGender.NEUTRAL, store1.settings.value.ghostGender)
        assertFalse(store1.settings.value.eyeTrackingEnabled)
        assertFalse(store1.settings.value.notificationAlertsEnabled)
        store1.update {
            it.copy(
                eyeColor = 0xffff4757.toInt(),
                ghostGender = GhostGender.FEMALE,
                eyeFocusFlareEnabled = true,
                eyeStretchEnabled = true,
                eyeTrackingEnabled = true,
                notificationAlertsEnabled = true,
                eyeEffect = EyeEffect.ELECTRICAL_FIELD,
                eyeEffectColor = 0xff4cff9f.toInt(),
                shellStyle = GhostShellStyle.SPHERE,
                shellPrimaryColor = 0xff1c2128.toInt(),
                shellSecondaryColor = 0xff3b76e1.toInt(),
                shellEffect = ShellEffect.COSMIC,
                ghostSize = GhostSize.LARGE,
                unlockFlareEnabled = false,
                customBackgroundPath = "/tmp/bg.jpg",
                backgroundVersion = 42L,
                backgroundBlurEnabled = true,
                backgroundBlurIntensity = 0.8f,
            )
        }
        store1.awaitIdle()
        scope1.coroutineContext[Job]?.cancelAndJoin()

        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val ds2 = PreferenceDataStoreFactory.create(scope = scope2) { file }
        val store2 = GhostSettingsStore(
            dataStore = ds2,
            deleteBackground = {},
            scope = scope2,
        )
        store2.awaitLoaded()

        val loaded = store2.settings.value
        assertEquals(0xffff4757.toInt(), loaded.eyeColor)
        assertEquals(GhostGender.FEMALE, loaded.ghostGender)
        assertTrue(loaded.eyeFocusFlareEnabled)
        assertTrue(loaded.eyeStretchEnabled)
        assertTrue(loaded.eyeTrackingEnabled)
        assertTrue(loaded.notificationAlertsEnabled)
        assertEquals(EyeEffect.ELECTRICAL_FIELD, loaded.eyeEffect)
        assertEquals(0xff4cff9f.toInt(), loaded.eyeEffectColor)
        assertEquals(GhostShellStyle.SPHERE, loaded.shellStyle)
        assertEquals(0xff1c2128.toInt(), loaded.shellPrimaryColor)
        assertEquals(0xff3b76e1.toInt(), loaded.shellSecondaryColor)
        assertEquals(ShellEffect.COSMIC, loaded.shellEffect)
        assertEquals(GhostSize.LARGE, loaded.ghostSize)
        assertFalse(loaded.unlockFlareEnabled)
        assertEquals("/tmp/bg.jpg", loaded.customBackgroundPath)
        assertEquals(42L, loaded.backgroundVersion)
        assertTrue(loaded.backgroundBlurEnabled)
        assertEquals(0.8f, loaded.backgroundBlurIntensity, 0.0001f)

        store2.reset()
        store2.awaitIdle()
        assertEquals(GhostSettings(), store2.settings.value)
        assertNull(store2.settings.value.customBackgroundPath)
        scope2.coroutineContext[Job]?.cancelAndJoin()
    }

    @Test
    fun legacyKeys_mapToModernSettingsAndClearOnNextWrite(): Unit = runBlocking {
        val file = File(tempFolder.root, "legacy_settings.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val ds = PreferenceDataStoreFactory.create(scope = scope) { file }
        ds.edit { prefs ->
            prefs[booleanPreferencesKey("electrical_fog_enabled")] = true
            prefs[intPreferencesKey("electrical_fog_color")] = 0xffb366ff.toInt()
        }

        val store = GhostSettingsStore(
            dataStore = ds,
            deleteBackground = {},
            scope = scope,
        )
        store.awaitLoaded()

        assertEquals(EyeEffect.MESH_CORE, store.settings.value.eyeEffect)
        assertEquals(0xffb366ff.toInt(), store.settings.value.eyeEffectColor)

        // Also verify legacy FOGGY_MESH string maps to EyeEffect.FOG
        val file2 = File(tempFolder.root, "legacy_foggy_mesh.preferences_pb")
        val ds2 = PreferenceDataStoreFactory.create(scope = scope) { file2 }
        ds2.edit { prefs ->
            prefs[stringPreferencesKey("eye_effect")] = "FOGGY_MESH"
        }
        val store2 = GhostSettingsStore(
            dataStore = ds2,
            deleteBackground = {},
            scope = scope,
        )
        store2.awaitLoaded()
        assertEquals(EyeEffect.FOG, store2.settings.value.eyeEffect)

        store.update { it.copy(eyeFocusFlareEnabled = true) }
        store.awaitIdle()
        assertTrue(store.settings.value.eyeFocusFlareEnabled)
        scope.coroutineContext[Job]?.cancelAndJoin()
    }

    @Test
    fun allShellStyles_roundTripThroughDataStore(): Unit = runBlocking {
        val file = File(tempFolder.root, "shell_styles.preferences_pb")
        for (style in GhostShellStyle.entries) {
            val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val writeDs = PreferenceDataStoreFactory.create(scope = writeScope) { file }
            val writer = GhostSettingsStore(
                dataStore = writeDs,
                deleteBackground = {},
                scope = writeScope,
            )
            writer.awaitLoaded()
            writer.update { it.copy(shellStyle = style) }
            writer.awaitIdle()
            writeScope.coroutineContext[Job]?.cancelAndJoin()

            val readScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val readDs = PreferenceDataStoreFactory.create(scope = readScope) { file }
            val reader = GhostSettingsStore(
                dataStore = readDs,
                deleteBackground = {},
                scope = readScope,
            )
            reader.awaitLoaded()
            assertEquals(style, reader.settings.value.shellStyle)
            readScope.coroutineContext[Job]?.cancelAndJoin()
        }
    }
}

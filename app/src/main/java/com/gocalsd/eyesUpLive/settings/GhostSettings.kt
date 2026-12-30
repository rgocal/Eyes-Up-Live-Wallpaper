package com.gocalsd.eyesUpLive.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gocalsd.eyesUpLive.wallpaper.CustomBackgroundManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * Visual overlay presets rendered inside the eye core housing by
 * [com.gocalsd.eyesUpLive.retina.GhostEye].
 */
enum class EyeEffect(val label: String, val description: String) {
    NONE("None", "Clean core housing"),
    FOG("Fog", "Soft drifting mist behind the eye"),
    ELECTRICAL_FOG("Electrical Fog", "Drifting foggy glare with arcs"),
    MESH_CORE("Mesh Core", "Triangulated core energy lattice"),
    ELECTRICAL_FIELD("Electrical Field", "Rippling field rings & branching arcs"),
}

/**
 * Dynamic environmental and energy effects applied to the Ghost shell by
 * [com.gocalsd.eyesUpLive.shell.GhostShell] implementations and their specialized `shellEffects`
 * renderers, driven by simulation timers and device telemetry in
 * [com.gocalsd.eyesUpLive.retina.EyeMotion].
 */
enum class ShellEffect(val label: String, val description: String) {
    NONE("None", "Clean metallic shell"),
    RUST("Rust Buildup", "Rust builds over time; shake to revive"),
    FROST("Frost & Ice", "Ice chunks build up; shake to shatter"),
    ELECTRICAL_SURGE("Electrical Surge", "Energy web tinted to eye; shake to spike"),
    COSMIC("Cosmic", "Starlit nebula shell; shake for stardust"),
    FLORA("Floral Vines", "Vines & blossoms grow; shake for petals"),
    SOLAR("Solar Flames", "Flames intensify with device heat; shake to erupt"),
}

/**
 * Relative Ghost scale presets expressed as [radiusFraction] of the smaller viewport dimension,
 * consumed by both [com.gocalsd.eyesUpLive.MainActivity] preview and
 * [com.gocalsd.eyesUpLive.wallpaper.GhostWallpaperService].
 */
enum class GhostSize(
    val label: String,
    val description: String,
    val radiusFraction: Float,
) {
    COMPACT("Compact", "Minimal footprint behind app icons", 0.068f),
    SMALL("Small", "Subtle framing with extra backdrop room", 0.086f),
    MEDIUM("Medium", "Balanced default size", 0.105f),
    LARGE("Large", "Bold, full-width presence", 0.122f),
}

/**
 * Structural Ghost shell geometry variants instantiated via
 * [com.gocalsd.eyesUpLive.shell.createGhostShell].
 */
enum class GhostShellStyle(
    val label: String,
    val description: String,
    val secondaryAccentDescription: String,
) {
    CLASSIC(
        label = "Little Light",
        description = "You ghost who fought the Witness",
        secondaryAccentDescription = "Top and bottom shell tips",
    ),
    SPHERE(
        label = "Orbital",
        description = "For ghost who want to conceal their feelings",
        secondaryAccentDescription = "Orbital inlays and polar keystones",
    ),
    HEX_BASTION(
        label = "Bastion",
        description = "For ghost who serve to protect",
        secondaryAccentDescription = "Crown hex crests and flank brackets",
    ),
    ASTROLABE(
        label = "Astrolabe",
        description = "For ghost who take inspiration from ancient relics of the past",
        secondaryAccentDescription = "Orbital ring inlays, brackets, and spire finials",
    ),
    VALKYRIE(
        label = "Valkyrie",
        description = "For ghost who take inspiration from moths and fairies",
        secondaryAccentDescription = "Swept wing stripes, visor crests, and keel tip",
    ),
    PRISM_MONOLITH(
        label = "Monolith",
        description = "For ghost who take the responsibility of broadcasting radio signals back to the tower",
        secondaryAccentDescription = "Faceted crystal prism cores and monolith inlays",
    ),
    LUCENT_COWL(
        label = "Lucent Cowl",
        description = "For ghost forged in royalty",
        secondaryAccentDescription = "Inner brow prongs, gorget recess, and under-cradle",
    ),
}

/**
 * Stylistic expression and motion personality preset applied to the Ghost eye rendering
 * ([com.gocalsd.eyesUpLive.retina.GhostEye]) and motion dynamics
 * ([com.gocalsd.eyesUpLive.retina.EyeMotion]).
 */
enum class GhostGender(
    val label: String,
    val description: String,
) {
    NEUTRAL(
        label = "Neutral",
        description = "Balanced Ghost lens and steady motion",
    ),
    MALE(
        label = "Male",
        description = "Angular tactical brow, crisp reticle, and snappy gaze",
    ),
    FEMALE(
        label = "Female",
        description = "Swept winged aperture, luminous iris, and fluid motion",
    ),
}

/**
 * Complete user configuration model for the Ghost appearance, motion effects, and wallpaper
 * backdrop.
 *
 * Persisted by [GhostSettingsStore] and read reactively by
 * [com.gocalsd.eyesUpLive.MainActivity] (`GhostWallpaperSetup` + `GhostEyePreview`) as well as
 * [com.gocalsd.eyesUpLive.wallpaper.GhostWallpaperService].
 */
data class GhostSettings(
    val eyeColor: Int = DEFAULT_EYE_COLOR,
    val ghostGender: GhostGender = GhostGender.NEUTRAL,
    val eyeFocusFlareEnabled: Boolean = false,
    val eyeStretchEnabled: Boolean = false,
    val eyeTrackingEnabled: Boolean = false,
    val notificationAlertsEnabled: Boolean = false,
    val eyeEffect: EyeEffect = EyeEffect.NONE,
    val eyeEffectColor: Int = DEFAULT_EFFECT_COLOR,
    val shellStyle: GhostShellStyle = GhostShellStyle.CLASSIC,
    val shellPrimaryColor: Int = DEFAULT_SHELL_PRIMARY_COLOR,
    val shellSecondaryColor: Int = DEFAULT_SHELL_SECONDARY_COLOR,
    val shellEffect: ShellEffect = ShellEffect.NONE,
    val ghostSize: GhostSize = GhostSize.MEDIUM,
    val unlockFlareEnabled: Boolean = true,
    val customBackgroundPath: String? = null,
    val backgroundVersion: Long = 0L,
    val backgroundBlurEnabled: Boolean = false,
    val backgroundBlurIntensity: Float = DEFAULT_BACKGROUND_BLUR_INTENSITY,
) {
    val hasCustomBackground: Boolean
        get() = !customBackgroundPath.isNullOrBlank()

    companion object {
        const val DEFAULT_EYE_COLOR: Int = 0xff59eaff.toInt()
        const val DEFAULT_EFFECT_COLOR: Int = 0xff59eaff.toInt()
        const val DEFAULT_SHELL_PRIMARY_COLOR: Int = 0xffffffff.toInt()
        const val DEFAULT_SHELL_SECONDARY_COLOR: Int = 0xffd88b3b.toInt()
        const val DEFAULT_BACKGROUND_BLUR_INTENSITY: Float = 0.45f

        val PRESET_COLORS: List<Pair<String, Int>> = listOf(
            "Arc Cyan" to 0xff59eaff.toInt(),
            "Electric Blue" to 0xff4c8dff.toInt(),
            "Solar Gold" to 0xffffb347.toInt(),
            "Crimson" to 0xffff4757.toInt(),
            "Void Violet" to 0xffb366ff.toInt(),
            "Strand Green" to 0xff4cff9f.toInt(),
            "Pure Light" to 0xfff0fbff.toInt(),
        )

        val SHELL_PRESET_COLORS: List<Pair<String, Int>> = listOf(
            "Classic White" to 0xffffffff.toInt(),
            "Classic Gold" to 0xffd88b3b.toInt(),
            "Gunmetal" to 0xff6b7785.toInt(),
            "Obsidian" to 0xff1c2128.toInt(),
            "Crimson" to 0xffd63447.toInt(),
            "Cobalt" to 0xff3b76e1.toInt(),
            "Void Violet" to 0xff8c52ff.toInt(),
            "Olive" to 0xff5b7c54.toInt(),
        )
    }
}

private const val DATASTORE_NAME = "ghost_settings"

private val Context.ghostSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = DATASTORE_NAME,
    produceMigrations = { context ->
        listOf(SharedPreferencesMigration(context, DATASTORE_NAME))
    },
)

/**
 * Thread-safe, DataStore-backed repository for [GhostSettings] shared across the configuration UI
 * and live wallpaper service.
 *
 * ### Internal Concurrency Model
 * - **Optimistic Reactive State**: [update] atomically increments [inFlightEdits] under [lock],
 *   updates [_settings] immediately so UI sliders/pickers feel instantaneous, and enqueues an
 *   [EditOp.Transform] onto the unbounded [editChannel].
 * - **Serialized Persistence**: A single collector coroutine drains [editChannel] sequentially
 *   against `dataStore.edit`, ensuring rapid back-to-back updates never race or lose fields.
 * - **Read Suppression During Edits**: DataStore snapshots collected in the background do not
 *   overwrite [_settings] while [inFlightEdits] > 0, preventing momentary stale slider snapbacks.
 * - **Legacy Migration**: Migrates prior `SharedPreferences` keys (`electrical_fog_enabled`,
 *   `electrical_fog_color`, `"FOGGY_MESH"`) seamlessly in [readFromPrefs] and removes obsolete keys
 *   on write.
 */
class GhostSettingsStore internal constructor(
    private val dataStore: DataStore<Preferences>,
    private val deleteBackground: (String?) -> Unit,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private sealed interface EditOp {
        class Transform(val transform: (GhostSettings) -> GhostSettings) : EditOp
        class Barrier(val done: CompletableDeferred<Unit>) : EditOp
    }

    private val lock = Any()
    private var inFlightEdits = 0
    private val editChannel = Channel<EditOp>(Channel.UNLIMITED)
    private val initialLoad = CompletableDeferred<Unit>()

    private val _settings = MutableStateFlow(GhostSettings())
    val settings: StateFlow<GhostSettings> = _settings.asStateFlow()

    init {
        scope.launch {
            try {
                dataStore.data
                    .catch { e ->
                        if (e is IOException) emit(emptyPreferences()) else throw e
                    }
                    .collect { prefs ->
                        val loaded = readFromPrefs(prefs)
                        synchronized(lock) {
                            if (inFlightEdits == 0) {
                                _settings.value = loaded
                            }
                        }
                        initialLoad.complete(Unit)
                    }
            } catch (t: Throwable) {
                initialLoad.completeExceptionally(t)
                throw t
            }
        }
        scope.launch {
            for (op in editChannel) {
                when (op) {
                    is EditOp.Transform -> {
                        var persisted: GhostSettings? = null
                        try {
                            dataStore.edit { prefs ->
                                val updated = op.transform(readFromPrefs(prefs))
                                writeToPrefs(prefs, updated)
                                persisted = updated
                            }
                        } finally {
                            synchronized(lock) {
                                inFlightEdits = (inFlightEdits - 1).coerceAtLeast(0)
                                val snapshot = persisted
                                if (inFlightEdits == 0 && snapshot != null) {
                                    _settings.value = snapshot
                                }
                            }
                        }
                    }
                    is EditOp.Barrier -> op.done.complete(Unit)
                }
            }
        }
    }

    fun update(transform: (GhostSettings) -> GhostSettings) {
        synchronized(lock) {
            inFlightEdits++
            _settings.value = transform(_settings.value)
            editChannel.trySend(EditOp.Transform(transform))
        }
    }

    fun reset() {
        deleteBackground(_settings.value.customBackgroundPath)
        update { GhostSettings() }
    }

    internal suspend fun awaitLoaded() {
        initialLoad.await()
    }

    internal suspend fun awaitIdle() {
        awaitLoaded()
        val barrier = CompletableDeferred<Unit>()
        editChannel.send(EditOp.Barrier(barrier))
        barrier.await()
    }

    private fun readFromPrefs(prefs: Preferences): GhostSettings {
        val storedEffect = prefs[KEY_EYE_EFFECT]
        val effect = if (storedEffect != null) {
            when (storedEffect) {
                "FOGGY_MESH" -> EyeEffect.FOG
                else -> EyeEffect.entries.firstOrNull { it.name == storedEffect } ?: EyeEffect.NONE
            }
        } else if (prefs[KEY_LEGACY_FOG_ENABLED] == true) {
            EyeEffect.MESH_CORE
        } else {
            EyeEffect.NONE
        }
        val storedShellStyle = prefs[KEY_SHELL_STYLE]
        val shellStyle = if (storedShellStyle != null) {
            GhostShellStyle.entries.firstOrNull { it.name == storedShellStyle } ?: GhostShellStyle.CLASSIC
        } else {
            GhostShellStyle.CLASSIC
        }
        val storedShellEffect = prefs[KEY_SHELL_EFFECT]
        val shellEffect = if (storedShellEffect != null) {
            ShellEffect.entries.firstOrNull { it.name == storedShellEffect } ?: ShellEffect.NONE
        } else {
            ShellEffect.NONE
        }
        val storedGhostSize = prefs[KEY_GHOST_SIZE]
        val ghostSize = if (storedGhostSize != null) {
            GhostSize.entries.firstOrNull { it.name == storedGhostSize } ?: GhostSize.MEDIUM
        } else {
            GhostSize.MEDIUM
        }
        val storedGhostGender = prefs[KEY_GHOST_GENDER]
        val ghostGender = if (storedGhostGender != null) {
            GhostGender.entries.firstOrNull { it.name == storedGhostGender } ?: GhostGender.NEUTRAL
        } else {
            GhostGender.NEUTRAL
        }
        val effectColor = prefs[KEY_EFFECT_COLOR]
            ?: prefs[KEY_LEGACY_FOG_COLOR]
            ?: GhostSettings.DEFAULT_EFFECT_COLOR

        return GhostSettings(
            eyeColor = prefs[KEY_EYE_COLOR] ?: GhostSettings.DEFAULT_EYE_COLOR,
            ghostGender = ghostGender,
            eyeFocusFlareEnabled = prefs[KEY_EYE_FOCUS_FLARE] ?: false,
            eyeStretchEnabled = prefs[KEY_EYE_STRETCH] ?: false,
            eyeTrackingEnabled = prefs[KEY_EYE_TRACKING] ?: false,
            notificationAlertsEnabled = prefs[KEY_NOTIFICATION_ALERTS] ?: false,
            eyeEffect = effect,
            eyeEffectColor = effectColor,
            shellStyle = shellStyle,
            shellPrimaryColor = prefs[KEY_SHELL_PRIMARY_COLOR] ?: GhostSettings.DEFAULT_SHELL_PRIMARY_COLOR,
            shellSecondaryColor = prefs[KEY_SHELL_SECONDARY_COLOR] ?: GhostSettings.DEFAULT_SHELL_SECONDARY_COLOR,
            shellEffect = shellEffect,
            ghostSize = ghostSize,
            unlockFlareEnabled = prefs[KEY_UNLOCK_FLARE] ?: true,
            customBackgroundPath = prefs[KEY_CUSTOM_BG_PATH],
            backgroundVersion = prefs[KEY_CUSTOM_BG_VERSION] ?: 0L,
            backgroundBlurEnabled = prefs[KEY_BG_BLUR_ENABLED] ?: false,
            backgroundBlurIntensity = (prefs[KEY_BG_BLUR_INTENSITY] ?: GhostSettings.DEFAULT_BACKGROUND_BLUR_INTENSITY)
                .coerceIn(0f, 1f),
        )
    }

    private fun writeToPrefs(prefs: MutablePreferences, updated: GhostSettings) {
        prefs[KEY_EYE_COLOR] = updated.eyeColor
        prefs[KEY_GHOST_GENDER] = updated.ghostGender.name
        prefs[KEY_EYE_FOCUS_FLARE] = updated.eyeFocusFlareEnabled
        prefs[KEY_EYE_STRETCH] = updated.eyeStretchEnabled
        prefs[KEY_EYE_TRACKING] = updated.eyeTrackingEnabled
        prefs[KEY_NOTIFICATION_ALERTS] = updated.notificationAlertsEnabled
        prefs[KEY_EYE_EFFECT] = updated.eyeEffect.name
        prefs[KEY_EFFECT_COLOR] = updated.eyeEffectColor
        prefs[KEY_SHELL_STYLE] = updated.shellStyle.name
        prefs[KEY_SHELL_PRIMARY_COLOR] = updated.shellPrimaryColor
        prefs[KEY_SHELL_SECONDARY_COLOR] = updated.shellSecondaryColor
        prefs[KEY_SHELL_EFFECT] = updated.shellEffect.name
        prefs[KEY_GHOST_SIZE] = updated.ghostSize.name
        prefs[KEY_UNLOCK_FLARE] = updated.unlockFlareEnabled
        val bgPath = updated.customBackgroundPath
        if (bgPath != null) {
            prefs[KEY_CUSTOM_BG_PATH] = bgPath
        } else {
            prefs.remove(KEY_CUSTOM_BG_PATH)
        }
        prefs[KEY_CUSTOM_BG_VERSION] = updated.backgroundVersion
        prefs[KEY_BG_BLUR_ENABLED] = updated.backgroundBlurEnabled
        prefs[KEY_BG_BLUR_INTENSITY] = updated.backgroundBlurIntensity.coerceIn(0f, 1f)
        prefs.remove(KEY_LEGACY_FOG_ENABLED)
        prefs.remove(KEY_LEGACY_FOG_COLOR)
    }

    companion object {
        private val KEY_EYE_COLOR = intPreferencesKey("eye_color")
        private val KEY_GHOST_GENDER = stringPreferencesKey("ghost_gender")
        private val KEY_EYE_FOCUS_FLARE = booleanPreferencesKey("eye_focus_flare")
        private val KEY_EYE_STRETCH = booleanPreferencesKey("eye_stretch")
        private val KEY_EYE_TRACKING = booleanPreferencesKey("eye_tracking_enabled")
        private val KEY_NOTIFICATION_ALERTS = booleanPreferencesKey("notification_alerts_enabled")
        private val KEY_EYE_EFFECT = stringPreferencesKey("eye_effect")
        private val KEY_EFFECT_COLOR = intPreferencesKey("eye_effect_color")
        private val KEY_SHELL_STYLE = stringPreferencesKey("shell_style")
        private val KEY_SHELL_PRIMARY_COLOR = intPreferencesKey("shell_primary_color")
        private val KEY_SHELL_SECONDARY_COLOR = intPreferencesKey("shell_secondary_color")
        private val KEY_SHELL_EFFECT = stringPreferencesKey("shell_effect")
        private val KEY_GHOST_SIZE = stringPreferencesKey("ghost_size")
        private val KEY_UNLOCK_FLARE = booleanPreferencesKey("unlock_flare")
        private val KEY_CUSTOM_BG_PATH = stringPreferencesKey("custom_bg_path")
        private val KEY_CUSTOM_BG_VERSION = longPreferencesKey("custom_bg_version")
        private val KEY_BG_BLUR_ENABLED = booleanPreferencesKey("bg_blur_enabled")
        private val KEY_BG_BLUR_INTENSITY = floatPreferencesKey("bg_blur_intensity")
        private val KEY_LEGACY_FOG_ENABLED = booleanPreferencesKey("electrical_fog_enabled")
        private val KEY_LEGACY_FOG_COLOR = intPreferencesKey("electrical_fog_color")

        @Volatile
        private var instance: GhostSettingsStore? = null

        fun get(context: Context): GhostSettingsStore =
            instance ?: synchronized(this) {
                instance ?: context.applicationContext.let { appCtx ->
                    GhostSettingsStore(
                        dataStore = appCtx.ghostSettingsDataStore,
                        deleteBackground = { path ->
                            CustomBackgroundManager.deleteCustomBackground(appCtx, path)
                        },
                    )
                }.also { instance = it }
            }
    }
}

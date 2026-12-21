package com.gocalsd.eyesUpLive

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class EyeEffect(val label: String, val description: String) {
    NONE("None", "Clean core housing"),
    FOG("Fog", "Soft drifting mist behind the eye"),
    ELECTRICAL_FOG("Electrical Fog", "Drifting foggy glare with arcs"),
    MESH_CORE("Mesh Core", "Triangulated core energy lattice"),
    ELECTRICAL_FIELD("Electrical Field", "Rippling field rings & branching arcs"),
}

enum class ShellEffect(val label: String, val description: String) {
    NONE("None", "Clean metallic shell"),
    RUST("Rust Buildup", "Rust builds over time; shake to revive"),
    FROST("Frost & Ice", "Ice chunks build up; shake to shatter"),
    ELECTRICAL_SURGE("Electrical Surge", "Energy web tinted to eye; shake to spike"),
    COSMIC("Cosmic", "Starlit nebula shell; shake for stardust"),
    FLORA("Floral Vines", "Vines & blossoms grow; shake for petals"),
    SOLAR("Solar Flames", "Flames radiate & scorch shell; shake to erupt"),
}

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

data class GhostSettings(
    val eyeColor: Int = DEFAULT_EYE_COLOR,
    val eyeFocusFlareEnabled: Boolean = false,
    val eyeStretchEnabled: Boolean = false,
    val eyeEffect: EyeEffect = EyeEffect.NONE,
    val eyeEffectColor: Int = DEFAULT_EFFECT_COLOR,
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

class GhostSettingsStore private constructor(
    private val appContext: Context,
    private val prefs: SharedPreferences,
) {
    private val _settings = MutableStateFlow(readFromPrefs())
    val settings: StateFlow<GhostSettings> = _settings.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _settings.value = readFromPrefs()
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun update(transform: (GhostSettings) -> GhostSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        prefs.edit()
            .putInt(KEY_EYE_COLOR, updated.eyeColor)
            .putBoolean(KEY_EYE_FOCUS_FLARE, updated.eyeFocusFlareEnabled)
            .putBoolean(KEY_EYE_STRETCH, updated.eyeStretchEnabled)
            .putString(KEY_EYE_EFFECT, updated.eyeEffect.name)
            .putInt(KEY_EFFECT_COLOR, updated.eyeEffectColor)
            .putInt(KEY_SHELL_PRIMARY_COLOR, updated.shellPrimaryColor)
            .putInt(KEY_SHELL_SECONDARY_COLOR, updated.shellSecondaryColor)
            .putString(KEY_SHELL_EFFECT, updated.shellEffect.name)
            .putString(KEY_GHOST_SIZE, updated.ghostSize.name)
            .putBoolean(KEY_UNLOCK_FLARE, updated.unlockFlareEnabled)
            .putString(KEY_CUSTOM_BG_PATH, updated.customBackgroundPath)
            .putLong(KEY_CUSTOM_BG_VERSION, updated.backgroundVersion)
            .putBoolean(KEY_BG_BLUR_ENABLED, updated.backgroundBlurEnabled)
            .putFloat(KEY_BG_BLUR_INTENSITY, updated.backgroundBlurIntensity.coerceIn(0f, 1f))
            .apply()
    }

    fun reset() {
        CustomBackgroundManager.deleteCustomBackground(appContext, _settings.value.customBackgroundPath)
        update { GhostSettings() }
    }

    private fun readFromPrefs(): GhostSettings {
        val storedEffect = prefs.getString(KEY_EYE_EFFECT, null)
        val effect = if (storedEffect != null) {
            when (storedEffect) {
                "FOGGY_MESH" -> EyeEffect.FOG
                else -> EyeEffect.entries.firstOrNull { it.name == storedEffect } ?: EyeEffect.NONE
            }
        } else if (prefs.getBoolean(KEY_LEGACY_FOG_ENABLED, false)) {
            EyeEffect.MESH_CORE
        } else {
            EyeEffect.NONE
        }
        val storedShellEffect = prefs.getString(KEY_SHELL_EFFECT, null)
        val shellEffect = if (storedShellEffect != null) {
            ShellEffect.entries.firstOrNull { it.name == storedShellEffect } ?: ShellEffect.NONE
        } else {
            ShellEffect.NONE
        }
        val storedGhostSize = prefs.getString(KEY_GHOST_SIZE, null)
        val ghostSize = if (storedGhostSize != null) {
            GhostSize.entries.firstOrNull { it.name == storedGhostSize } ?: GhostSize.MEDIUM
        } else {
            GhostSize.MEDIUM
        }
        val effectColor = if (prefs.contains(KEY_EFFECT_COLOR)) {
            prefs.getInt(KEY_EFFECT_COLOR, GhostSettings.DEFAULT_EFFECT_COLOR)
        } else {
            prefs.getInt(KEY_LEGACY_FOG_COLOR, GhostSettings.DEFAULT_EFFECT_COLOR)
        }
        return GhostSettings(
            eyeColor = prefs.getInt(KEY_EYE_COLOR, GhostSettings.DEFAULT_EYE_COLOR),
            eyeFocusFlareEnabled = prefs.getBoolean(KEY_EYE_FOCUS_FLARE, false),
            eyeStretchEnabled = prefs.getBoolean(KEY_EYE_STRETCH, false),
            eyeEffect = effect,
            eyeEffectColor = effectColor,
            shellPrimaryColor = prefs.getInt(KEY_SHELL_PRIMARY_COLOR, GhostSettings.DEFAULT_SHELL_PRIMARY_COLOR),
            shellSecondaryColor = prefs.getInt(KEY_SHELL_SECONDARY_COLOR, GhostSettings.DEFAULT_SHELL_SECONDARY_COLOR),
            shellEffect = shellEffect,
            ghostSize = ghostSize,
            unlockFlareEnabled = prefs.getBoolean(KEY_UNLOCK_FLARE, true),
            customBackgroundPath = prefs.getString(KEY_CUSTOM_BG_PATH, null),
            backgroundVersion = prefs.getLong(KEY_CUSTOM_BG_VERSION, 0L),
            backgroundBlurEnabled = prefs.getBoolean(KEY_BG_BLUR_ENABLED, false),
            backgroundBlurIntensity = prefs.getFloat(
                KEY_BG_BLUR_INTENSITY,
                GhostSettings.DEFAULT_BACKGROUND_BLUR_INTENSITY,
            ).coerceIn(0f, 1f),
        )
    }

    companion object {
        private const val PREFS_NAME = "ghost_settings"
        private const val KEY_EYE_COLOR = "eye_color"
        private const val KEY_EYE_FOCUS_FLARE = "eye_focus_flare"
        private const val KEY_EYE_STRETCH = "eye_stretch"
        private const val KEY_EYE_EFFECT = "eye_effect"
        private const val KEY_EFFECT_COLOR = "eye_effect_color"
        private const val KEY_SHELL_PRIMARY_COLOR = "shell_primary_color"
        private const val KEY_SHELL_SECONDARY_COLOR = "shell_secondary_color"
        private const val KEY_SHELL_EFFECT = "shell_effect"
        private const val KEY_GHOST_SIZE = "ghost_size"
        private const val KEY_UNLOCK_FLARE = "unlock_flare"
        private const val KEY_CUSTOM_BG_PATH = "custom_bg_path"
        private const val KEY_CUSTOM_BG_VERSION = "custom_bg_version"
        private const val KEY_BG_BLUR_ENABLED = "bg_blur_enabled"
        private const val KEY_BG_BLUR_INTENSITY = "bg_blur_intensity"
        private const val KEY_LEGACY_FOG_ENABLED = "electrical_fog_enabled"
        private const val KEY_LEGACY_FOG_COLOR = "electrical_fog_color"

        @Volatile
        private var instance: GhostSettingsStore? = null

        fun get(context: Context): GhostSettingsStore =
            instance ?: synchronized(this) {
                instance ?: context.applicationContext.let { appCtx ->
                    GhostSettingsStore(
                        appContext = appCtx,
                        prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
                    )
                }.also { instance = it }
            }
    }
}

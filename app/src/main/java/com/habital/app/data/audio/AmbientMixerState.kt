package com.habital.app.data.audio

enum class AmbientPreset(
    val label: String,
    val rain: Float,
    val wind: Float,
    val campfire: Float,
    val crickets: Float,
    val waves: Float,
) {
    OFF("Off", 0f, 0f, 0f, 0f, 0f),
    QUIET_CAMP("Quiet Camp", 0f, 0.20f, 0.55f, 0.30f, 0f),
    RAINY_WATCH("Rainy Watch", 0.65f, 0.30f, 0.25f, 0f, 0f),
    FOREST_DUSK("Forest Dusk", 0.15f, 0.35f, 0f, 0.50f, 0.25f),
}

data class AmbientMixState(
    val enabled: Boolean = false,
    val rain: Float = 0f,
    val wind: Float = 0f,
    val campfire: Float = 0f,
    val crickets: Float = 0f,
    val waves: Float = 0f,
) {
    fun clamped(): AmbientMixState = copy(
        rain = rain.coerceIn(0f, 1f),
        wind = wind.coerceIn(0f, 1f),
        campfire = campfire.coerceIn(0f, 1f),
        crickets = crickets.coerceIn(0f, 1f),
        waves = waves.coerceIn(0f, 1f),
    )

    val hasActiveAudio: Boolean
        get() = enabled && (
            rain > 0.001f ||
                wind > 0.001f ||
                campfire > 0.001f ||
                crickets > 0.001f ||
                waves > 0.001f
            )

    fun matchingPreset(): AmbientPreset? =
        AmbientPreset.entries.firstOrNull { preset ->
            kotlin.math.abs(rain - preset.rain) < 0.01f &&
                kotlin.math.abs(wind - preset.wind) < 0.01f &&
                kotlin.math.abs(campfire - preset.campfire) < 0.01f &&
                kotlin.math.abs(crickets - preset.crickets) < 0.01f &&
                kotlin.math.abs(waves - preset.waves) < 0.01f
        }

    companion object {
        fun fromPreset(preset: AmbientPreset): AmbientMixState = AmbientMixState(
            enabled = preset != AmbientPreset.OFF,
            rain = preset.rain,
            wind = preset.wind,
            campfire = preset.campfire,
            crickets = preset.crickets,
            waves = preset.waves,
        )
    }
}

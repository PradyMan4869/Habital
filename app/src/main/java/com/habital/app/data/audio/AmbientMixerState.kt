package com.habital.app.data.audio

import kotlin.math.abs
import kotlin.math.pow

enum class AmbientPreset(
    val label: String,
    val rain: Float,
    val wind: Float,
    val campfire: Float,
    val crickets: Float,
    val waves: Float,
    val thunder: Float = 0f,
    val stream: Float = 0f,
    val chimes: Float = 0f,
) {
    OFF("Off", 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
    QUIET_CAMP("Quiet Camp", 0f, 0.25f, 0.65f, 0.35f, 0f, 0f, 0f, 0f),
    RAINY_WATCH("Rainy Watch", 0.70f, 0.35f, 0.30f, 0f, 0f, 0.25f, 0f, 0f),
    FOREST_DUSK("Forest Dusk", 0.15f, 0.35f, 0f, 0.55f, 0.20f, 0f, 0.30f, 0.15f),
    STORM_SHELTER("Storm Shelter", 0.80f, 0.50f, 0.45f, 0f, 0f, 0.65f, 0f, 0f),
    MOUNTAIN_STREAM("Mountain Stream", 0f, 0.25f, 0f, 0.25f, 0f, 0f, 0.70f, 0.30f),
}

data class AmbientMixState(
    val enabled: Boolean = false,
    val rain: Float = 0f,
    val wind: Float = 0f,
    val campfire: Float = 0f,
    val crickets: Float = 0f,
    val waves: Float = 0f,
    val thunder: Float = 0f,
    val stream: Float = 0f,
    val chimes: Float = 0f,
) {
    fun clamped(): AmbientMixState = copy(
        rain = rain.coerceIn(0f, 1f),
        wind = wind.coerceIn(0f, 1f),
        campfire = campfire.coerceIn(0f, 1f),
        crickets = crickets.coerceIn(0f, 1f),
        waves = waves.coerceIn(0f, 1f),
        thunder = thunder.coerceIn(0f, 1f),
        stream = stream.coerceIn(0f, 1f),
        chimes = chimes.coerceIn(0f, 1f),
    )

    val hasActiveAudio: Boolean
        get() = enabled && (
            rain > 0.001f ||
                wind > 0.001f ||
                campfire > 0.001f ||
                crickets > 0.001f ||
                waves > 0.001f ||
                thunder > 0.001f ||
                stream > 0.001f ||
                chimes > 0.001f
            )

    fun matchingPreset(): AmbientPreset? =
        AmbientPreset.entries.firstOrNull { preset ->
            abs(rain - preset.rain) < 0.01f &&
                abs(wind - preset.wind) < 0.01f &&
                abs(campfire - preset.campfire) < 0.01f &&
                abs(crickets - preset.crickets) < 0.01f &&
                abs(waves - preset.waves) < 0.01f &&
                abs(thunder - preset.thunder) < 0.01f &&
                abs(stream - preset.stream) < 0.01f &&
                abs(chimes - preset.chimes) < 0.01f
        }

    companion object {
        const val PERCEPTUAL_EXPONENT = 2.2f

        /** Maps a linear slider value (0..1) onto a smooth perceptual loudness curve. */
        fun perceptualGain(sliderLevel: Float): Float =
            sliderLevel.coerceIn(0f, 1f).toDouble().pow(PERCEPTUAL_EXPONENT.toDouble()).toFloat()

        fun fromPreset(preset: AmbientPreset): AmbientMixState = AmbientMixState(
            enabled = preset != AmbientPreset.OFF,
            rain = preset.rain,
            wind = preset.wind,
            campfire = preset.campfire,
            crickets = preset.crickets,
            waves = preset.waves,
            thunder = preset.thunder,
            stream = preset.stream,
            chimes = preset.chimes,
        )
    }
}

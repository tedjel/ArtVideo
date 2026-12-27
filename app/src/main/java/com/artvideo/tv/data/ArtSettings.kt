package com.artvideo.tv.data

/** The choices behind the five controls on the Art settings screen. */
object ArtSettings {
    class Brightness(val label: String, val dim: Float)
    class Warmth(val label: String, val tint: Float)
    class Mat(val label: String, val width: Int)
    class MatColour(val label: String, val argb: Long)
    class TurnOff(val label: String, val millis: Long?)

    val brightness = listOf(
        Brightness("100%", 0f),
        Brightness("85%", .15f),
        Brightness("70%", .3f),
        Brightness("50%", .5f),
        Brightness("30%", .7f),
    )
    val warmth = listOf(
        Warmth("Neutral", 0f),
        Warmth("Soft", .06f),
        Warmth("Warm", .13f),
        Warmth("Candlelight", .22f),
    )
    val mat = listOf(Mat("None", 0), Mat("Slim", 60), Mat("Classic", 110), Mat("Wide", 170))
    val matColour = listOf(
        MatColour("Warm white", 0xFFEFECE4),
        MatColour("Stone", 0xFFB9B5AB),
        MatColour("Sage", 0xFF93A393),
        MatColour("Charcoal", 0xFF2B2E30),
    )
    val turnOffAfter = listOf(
        TurnOff("Never", null),
        TurnOff("1 hour", 3_600_000),
        TurnOff("2 hours", 7_200_000),
        TurnOff("4 hours", 14_400_000),
    )
}

enum class ArtControl(val label: String, val options: List<String>, private val upStep: Int = 1) {
    // Brightness is listed brightest first, so "up" walks back through the list.
    BRIGHTNESS("Brightness", ArtSettings.brightness.map { it.label }, upStep = -1),
    WARMTH("Warmth", ArtSettings.warmth.map { it.label }),
    MAT("Mat", ArtSettings.mat.map { it.label }),
    MAT_COLOUR("Mat colour", ArtSettings.matColour.map { it.label }),
    TURN_OFF_AFTER("Turn off after", ArtSettings.turnOffAfter.map { it.label });

    /** Up or down on the remote: one step, stopping at either end. */
    fun step(index: Int, up: Boolean): Int =
        (index + if (up) upStep else -upStep).coerceIn(options.indices)

    /** OK on the remote: the next choice, starting over after the last. */
    fun cycle(index: Int): Int = (index + 1) % options.size

    fun read(display: DisplaySettings, turnOffAfter: Int): Int = when (this) {
        BRIGHTNESS -> display.brightness
        WARMTH -> display.warmth
        MAT -> display.mat
        MAT_COLOUR -> display.matColour
        TURN_OFF_AFTER -> turnOffAfter
    }.coerceIn(options.indices)

    /** Applies [index] to [display]. [TURN_OFF_AFTER] isn't per artwork, so it leaves it unchanged. */
    fun write(display: DisplaySettings, index: Int): DisplaySettings = when (this) {
        BRIGHTNESS -> display.copy(brightness = index)
        WARMTH -> display.copy(warmth = index)
        MAT -> display.copy(mat = index)
        MAT_COLOUR -> display.copy(matColour = index)
        TURN_OFF_AFTER -> display
    }
}

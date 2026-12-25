package pl.onegeekypal.homepurser.background

/**
 * The three colours of each palette used by Drift, Aurora, Bloom and Tilt light (DESIGN.md,
 * Backgrounds). Every colour sits at the same lightness as Sky light, so secondary text keeps
 * 4.5:1 wherever a shape lands. Renderers blend them over the canvas with normal alpha only,
 * which never goes past a palette colour.
 */
object AbstractPalettes {
    private const val LIGHT_LIGHTNESS = 0.93
    private const val DARK_LIGHTNESS = 0.31
    private const val INCREASED_CONTRAST_KEEP = 0.6

    private data class Spec(
        val hues: List<Double>,
        val lightChroma: Double,
        val darkChroma: Double,
    )

    private val specs =
        mapOf(
            BackgroundPaletteName.Lagoon to Spec(listOf(200.0, 222.0, 248.0), 0.045, 0.075),
            BackgroundPaletteName.Mist to Spec(listOf(225.0, 250.0, 272.0), 0.025, 0.045),
            BackgroundPaletteName.Heather to Spec(listOf(282.0, 302.0, 322.0), 0.045, 0.080),
            BackgroundPaletteName.Rosewood to Spec(listOf(322.0, 338.0, 354.0), 0.040, 0.060),
            BackgroundPaletteName.Glacier to Spec(listOf(195.0, 212.0, 285.0), 0.040, 0.070),
            BackgroundPaletteName.Twilight to Spec(listOf(262.0, 290.0, 330.0), 0.045, 0.080),
            BackgroundPaletteName.Ocean to Spec(listOf(232.0, 246.0, 262.0), 0.050, 0.090),
            BackgroundPaletteName.SeaGlass to Spec(listOf(192.0, 205.0, 218.0), 0.040, 0.065),
        )

    /**
     * Plain's faint pool of light: a canvas tone a little lighter than the canvas, never
     * reaching the card colour in dark mode. Repeated three times like a palette.
     */
    val plain: List<BackgroundColor> =
        List(3) {
            BackgroundColor(
                light = 0xFFFAFBFCL,
                dark = 0xFF1A1D23L,
                lightIncreasedContrast = 0xFFFAFBFCL,
                darkIncreasedContrast = 0xFF161920L,
            )
        }

    /** Sky light uses one colour; repeated three times like a palette. */
    fun sky(color: BackgroundColor): List<BackgroundColor> = List(3) { color }

    fun colors(palette: BackgroundPaletteName): List<BackgroundColor> {
        val spec = specs.getValue(palette)
        return spec.hues.map { hue ->
            BackgroundColor(
                light = color(hue, spec, dark = false, increasedContrast = false),
                dark = color(hue, spec, dark = true, increasedContrast = false),
                lightIncreasedContrast = color(hue, spec, dark = false, increasedContrast = true),
                darkIncreasedContrast = color(hue, spec, dark = true, increasedContrast = true),
            )
        }
    }

    private fun color(
        hue: Double,
        spec: Spec,
        dark: Boolean,
        increasedContrast: Boolean,
    ): Long {
        var lightness = if (dark) DARK_LIGHTNESS else LIGHT_LIGHTNESS
        var chroma = if (dark) spec.darkChroma else spec.lightChroma
        if (increasedContrast) {
            val canvas = SkyPalette.oklabLightness(if (dark) SkyPalette.CANVAS_DARK else SkyPalette.CANVAS_LIGHT)
            lightness = canvas + (lightness - canvas) * INCREASED_CONTRAST_KEEP
            chroma *= INCREASED_CONTRAST_KEEP
        }
        return SkyPalette.oklchToArgb(lightness, chroma, hue)
    }
}

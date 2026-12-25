package pl.onegeekypal.homepurser.background

import io.github.xxfast.kstore.KStore
import io.github.xxfast.kstore.file.storeOf
import kotlinx.io.files.Path
import kotlinx.serialization.Serializable
import pl.onegeekypal.homepurser.store.files

/** The app background style, with its display name. See DESIGN.md, Backgrounds. */
@Serializable
enum class BackgroundStyle(
    val title: String,
) {
    /** The canvas token. */
    Plain("Plain"),

    /** A soft wash of the sky's colour behind the title, driven by the enabled signals. */
    Sky("Sky light"),

    /** A slow mesh of the palette's colours. */
    Drift("Drift"),

    /** Soft ribbons of the palette's colours, gently undulating. */
    Aurora("Aurora"),

    /** Colour rising softly from the bottom edge, slowly swelling. */
    Horizon("Horizon"),

    /** A soft pool of light that shifts as the device tilts. */
    Tilt("Tilt light"),
    ;

    /** Abstract styles use a [BackgroundPaletteName]; Plain and Sky light bring their own colour. */
    val isAbstract: Boolean get() = this == Drift || this == Aurora || this == Horizon || this == Tilt
}

/** Named colour sets for the abstract styles, with display names. See DESIGN.md, Backgrounds. */
@Serializable
enum class BackgroundPaletteName(
    val title: String,
) {
    Lagoon("Lagoon"),
    Mist("Mist"),
    Heather("Heather"),
    Rosewood("Rosewood"),
    Glacier("Glacier"),
    Twilight("Twilight"),
    Ocean("Ocean"),
    SeaGlass("Sea Glass"),
}

/** The app's light/dark appearance. [System] follows the device. */
@Serializable
enum class AppAppearance { System, Light, Dark }

/** Device-local background settings. Signals only apply to [BackgroundStyle.Sky]. */
@Serializable
data class BackgroundPreferences(
    val style: BackgroundStyle = BackgroundStyle.Plain,
    val followTimeOfDay: Boolean = true,
    val followWeather: Boolean = false,
    val followSeason: Boolean = false,
    /** The chosen `weather.*` entity; `null` means the first one Home Assistant reports. */
    val weatherEntityId: String? = null,
    val palette: BackgroundPaletteName = BackgroundPaletteName.Lagoon,
    val appearance: AppAppearance = AppAppearance.System,
)

/** KStore wrapper for [BackgroundPreferences], backed by `background_preferences.json`. */
internal object BackgroundPreferencesStore {
    private val store: KStore<BackgroundPreferences>? =
        files?.let { storeOf(file = Path("$it/background_preferences.json")) }

    suspend fun load(): BackgroundPreferences = store?.get() ?: BackgroundPreferences()

    suspend fun save(prefs: BackgroundPreferences) {
        store?.set(prefs)
    }
}

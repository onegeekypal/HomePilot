package pl.onegeekypal.homepurser.dashboard

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable

const val HOME_LAYOUT_SCHEMA_VERSION = 1

/**
 * Persisted layout choices for the Home, Room, Category and custom pages, per connection.
 *
 * Generated pages store only what the user changed (order, sizes, hidden devices), so devices
 * added in Home Assistant later still appear. Devices are referenced by registry identity with
 * the entity ID as a fallback, like overview favourites.
 */
@Serializable
data class HomeLayoutDocument(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val schemaVersion: Int = HOME_LAYOUT_SCHEMA_VERSION,
    val connections: Map<String, HomeLayout> = emptyMap(),
)

@Serializable
data class HomeLayout(
    /** Pinned Home widgets in order. Null means "not customised yet": Home shows suggestions. */
    val favourites: List<PinnedWidget>? = null,
    /** Scene and script identities for the Home scenes row. Null means automatic (all scenes). */
    val scenes: List<String>? = null,
    val rooms: Map<String, PageOverrides> = emptyMap(),
    val categories: Map<DashboardCategory, PageOverrides> = emptyMap(),
    /** Room order on Home; rooms not listed follow alphabetically. */
    val roomOrder: List<String> = emptyList(),
    val hiddenRooms: List<String> = emptyList(),
    val dashboards: List<CustomDashboard> = emptyList(),
    /** How each room card looks on Home. Rooms not listed use automatic choices. */
    val roomCards: Map<String, RoomCardOptions> = emptyMap(),
)

/** A room card's choices. Null fields are automatic. */
@Serializable
data class RoomCardOptions(
    val size: WidgetSize? = null,
    /** An `mdi:` icon name, like Home Assistant areas use. */
    val icon: String? = null,
    val accent: RoomAccent? = null,
    /** Identities of the sensors shown as the room's temperature and humidity. */
    val temperatureSensor: String? = null,
    val humiditySensor: String? = null,
    /** Identities of one-tap buttons on the card, or [ROOM_LIGHTS_BUTTON] for all the room's lights. */
    val quickButtons: List<String>? = null,
)

const val ROOM_LIGHTS_BUTTON = "room:lights"

/** Room card colours. Each maps to a palette colour on both platforms. */
@Serializable
enum class RoomAccent { Amber, Sage, Blue, Terracotta, Teal, Plum, Graphite }

enum class RoomSensorKind { Temperature, Humidity }

@Serializable
data class PinnedWidget(
    val identity: String,
    val entityId: String,
    val size: WidgetSize? = null,
)

/** Changes on top of a generated page. Unlisted devices keep their generated order and size. */
@Serializable
data class PageOverrides(
    val order: List<String> = emptyList(),
    val sizes: Map<String, WidgetSize> = emptyMap(),
    val hidden: List<String> = emptyList(),
    /** Devices the user added that the generated page would not show on its own. */
    val added: List<String> = emptyList(),
)

@Serializable
data class CustomDashboard(
    val id: String,
    val name: String,
    val icon: String? = null,
    val sections: List<CustomSection> = emptyList(),
)

@Serializable
data class CustomSection(
    val id: String,
    val title: String? = null,
    val widgets: List<PinnedWidget> = emptyList(),
)

/** Purpose-based groupings shown as status chips on Home and as their own pages. */
@Serializable
enum class DashboardCategory { Lights, Climate, Blinds, Security, Switches }

enum class DashboardRouteKind { Home, Room, Category, Custom }

/** A page in the Dashboard tab. [id] is the area ID, category name or custom dashboard ID. */
data class DashboardRoute(
    val kind: DashboardRouteKind,
    val id: String? = null,
) {
    companion object {
        val home = DashboardRoute(DashboardRouteKind.Home)

        fun room(areaId: String) = DashboardRoute(DashboardRouteKind.Room, areaId)

        fun category(category: DashboardCategory) = DashboardRoute(DashboardRouteKind.Category, category.name)

        fun custom(id: String) = DashboardRoute(DashboardRouteKind.Custom, id)
    }
}

// MARK: - UI state

data class DashboardWidgetUiState(
    /** Stable within its section: the device's registry identity. */
    val id: String,
    val card: DashboardCard,
    val size: WidgetSize,
    val supportedSizes: List<WidgetSize>,
    val isOnHome: Boolean,
    /** Set when the widget is shown outside its room, so similar names stay distinguishable. */
    val roomName: String? = null,
    /** What the widget shows at [size]; both platforms render this the same way. */
    val content: WidgetContent = WidgetSpecs.content(card, size),
    /** The last 24 hours, once loaded, for content that draws it. */
    val history: WidgetHistory? = null,
)

data class DashboardPageSectionUiState(
    val id: String,
    val title: String? = null,
    val subtitle: String? = null,
    val widgets: List<DashboardWidgetUiState>,
    /** Section-wide action such as "Turn off all lights". */
    val bulkAction: DashboardBulkActionUiState? = null,
    /** Custom dashboard sections can be renamed and removed; generated ones cannot. */
    val isUserSection: Boolean = false,
)

data class DashboardBulkActionUiState(
    val label: String,
    val entityIds: List<String>,
    val turnOn: Boolean,
)

data class DashboardStatusChipUiState(
    val category: DashboardCategory,
    val title: String,
    val value: String,
    /** True when the category needs a glance: lights on, something open or unlocked. */
    val isActive: Boolean,
    /** Average indoor temperature for the Climate chip, so platforms format it for the locale. */
    val temperature: Double? = null,
    /** The chip's colour meaning. */
    val tone: CardTone = category.tone(isActive),
)

data class DashboardRoomUiState(
    val areaId: String,
    val title: String,
    /** The chosen icon, else the Home Assistant area icon (`mdi:` name). */
    val icon: String?,
    val temperature: Double?,
    val activeLightCount: Int,
    val lightCount: Int,
    val deviceCount: Int,
    val alert: String?,
    val size: WidgetSize = WidgetSize.Large,
    val accent: RoomAccent? = null,
    val humidity: Double? = null,
    /** Doors, windows and garage doors currently open. */
    val openCount: Int = 0,
    val buttons: List<DashboardRoomButtonUiState> = emptyList(),
)

/** A one-tap button on a room card: all the room's lights, or one device's quick action. */
data class DashboardRoomButtonUiState(
    val id: String,
    val isRoomLights: Boolean,
    /** The device, for device buttons. Its card carries the quick action and state. */
    val widget: DashboardWidgetUiState? = null,
)

/** What the Customise Room sheet offers, with the current choices as entity IDs. */
data class DashboardRoomCustomisationUiState(
    val areaId: String,
    val title: String,
    val options: RoomCardOptions,
    val temperatureSensors: List<DashboardEntityCandidate>,
    val humiditySensors: List<DashboardEntityCandidate>,
    /** Devices that can be one-tap buttons: anything with a quick action. */
    val buttonDevices: List<DashboardEntityCandidate>,
    val temperatureSensorEntityId: String?,
    val humiditySensorEntityId: String?,
    /** Current buttons as entity IDs, with [ROOM_LIGHTS_BUTTON] kept as is. */
    val buttonEntityIds: List<String>,
    val hasLights: Boolean,
)

data class DashboardSceneUiState(
    val identity: String,
    val entityId: String,
    val title: String,
    val isScript: Boolean,
    val isAvailable: Boolean,
    val isPending: Boolean = false,
    /** Why the last activation failed, shown until the next attempt. */
    val error: String? = null,
)

internal fun sceneActionKey(identity: String): String = "scene:$identity"

data class DashboardNavigationEntryUiState(
    val route: DashboardRoute,
    val title: String,
    val icon: String?,
)

data class DashboardPageUiState(
    val route: DashboardRoute = DashboardRoute.home,
    val title: String = "Home",
    val chips: List<DashboardStatusChipUiState> = emptyList(),
    val attention: List<DashboardOverviewIssue> = emptyList(),
    val scenes: List<DashboardSceneUiState> = emptyList(),
    val sections: List<DashboardPageSectionUiState> = emptyList(),
    val rooms: List<DashboardRoomUiState> = emptyList(),
    /** Rooms hidden from Home, offered again in edit mode. */
    val hiddenRooms: List<DashboardRoomUiState> = emptyList(),
    /** Every page reachable from the title menu, grouped by kind. */
    val navigation: List<DashboardNavigationEntryUiState> = emptyList(),
    val isEditing: Boolean = false,
    val canUndo: Boolean = false,
    val isLoading: Boolean = true,
    /** The route no longer exists (room deleted, dashboard removed); platforms go back to Home. */
    val isMissing: Boolean = false,
    /** Controls are live only while connected; offline pages stay readable. */
    val isConnected: Boolean = false,
    /** A layout that could not be saved, or a stored layout in an unsupported format. */
    val error: String? = null,
    /** The saved layout file can't be read, so changes are blocked until layouts are reset. */
    val layoutUnsupported: Boolean = false,
)

/** What pages are built from: the connection's resolved entities and areas. */
internal data class DashboardPageSource(
    val connectionId: String?,
    val resolved: Map<String, ResolvedEntity>,
    val areas: List<pl.onegeekypal.homepurser.homeassistant.dataModels.AreaInfo>,
    val isLoading: Boolean,
    val isConnected: Boolean = false,
)

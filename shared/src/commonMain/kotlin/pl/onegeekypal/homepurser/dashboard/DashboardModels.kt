package pl.onegeekypal.homepurser.dashboard

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** One entity shown as a widget: what the composers hand to the card factory. Never persisted. */
internal data class DashboardItem(
    val id: String,
    val entityId: String,
    val variant: CardVariant,
    val rank: Long,
    val options: CardOptions = CardOptions(),
)

internal data class CardOptions(
    val titleOverride: String? = null,
    val showName: Boolean = true,
    val showState: Boolean = true,
)

enum class CardVariant {
    Toggle,
    Status,
    Value,
    Brightness,
    Speed,
    Position,
    Thermostat,
    Security,
}

enum class DashboardCardKind {
    Light,
    Toggle,
    Fan,
    Cover,
    Climate,
    Lock,
    Sensor,
    BinarySensor,
    Unsupported,
    Unavailable,
}

enum class CardActionStatus {
    Idle,
    Pending,
    Failed,
}

enum class DashboardCardActionRole { Standard, Security }

data class DashboardCardActionDescriptor(
    val label: String,
    val role: DashboardCardActionRole = DashboardCardActionRole.Standard,
    val requiresConfirmation: Boolean = false,
)

/** The one-tap action a widget's icon performs, or null when the icon only opens details. */
internal fun DashboardCard.quickAction(): DashboardCardActionDescriptor? =
    when (kind) {
        DashboardCardKind.Light, DashboardCardKind.Toggle, DashboardCardKind.Fan -> {
            isOn?.let { DashboardCardActionDescriptor(if (it) "Turn off" else "Turn on") }
        }

        DashboardCardKind.Cover -> {
            when (entityCard?.reportedState) {
                "open", "opening" -> DashboardCardActionDescriptor("Close").takeIf { entityCard.canClose }
                "closed", "closing" -> DashboardCardActionDescriptor("Open").takeIf { entityCard.canOpen }
                else -> null
            }
        }

        DashboardCardKind.Lock -> {
            when (entityCard?.reportedState) {
                "locked" -> DashboardCardActionDescriptor("Unlock", DashboardCardActionRole.Security, true)
                "unlocked" -> DashboardCardActionDescriptor("Lock", DashboardCardActionRole.Security)
                else -> null
            }
        }

        else -> {
            null
        }
    }

/** Runtime state of one entity widget. Kind-specific state lives in [entityCard]. */
data class DashboardCard(
    val itemId: String,
    val title: String,
    val subtitle: String? = null,
    val displayState: String,
    val entityCard: DashboardEntityCardUiState? = null,
    val isActive: Boolean = false,
    val actionStatus: CardActionStatus = CardActionStatus.Idle,
    val actionError: String? = null,
    val semanticTitle: String = title,
    val semanticState: String = displayState,
) {
    constructor(
        itemId: String,
        entityId: String,
        kind: DashboardCardKind,
        title: String,
        subtitle: String? = null,
        displayState: String,
        variant: CardVariant,
        isOn: Boolean? = null,
        value: Double? = null,
        unit: String? = null,
        percentage: Int? = null,
        modes: List<String> = emptyList(),
        selectedMode: String? = null,
        actionStatus: CardActionStatus = CardActionStatus.Idle,
        actionError: String? = null,
        semanticTitle: String = title,
        semanticState: String = displayState,
    ) : this(
        itemId = itemId,
        title = title,
        subtitle = subtitle,
        displayState = displayState,
        entityCard =
            DashboardEntityCardUiState(
                entityId = entityId,
                kind = kind,
                variant = variant,
                isOn = isOn,
                value = value,
                unit = unit,
                percentage = percentage,
                modes = modes,
                selectedMode = selectedMode,
                reportedState = displayState,
            ),
        isActive = isOn == true,
        actionStatus = actionStatus,
        actionError = actionError,
        semanticTitle = semanticTitle,
        semanticState = semanticState,
    )

    val entityId: String
        get() = entityCard?.entityId.orEmpty()

    val kind: DashboardCardKind
        get() = entityCard?.kind ?: DashboardCardKind.Unsupported

    val variant: CardVariant
        get() = entityCard?.variant ?: CardVariant.Status

    val isOn: Boolean?
        get() = entityCard?.isOn

    val value: Double?
        get() = entityCard?.value

    val unit: String?
        get() = entityCard?.unit

    val percentage: Int?
        get() = entityCard?.percentage

    val modes: List<String>
        get() = entityCard?.modes.orEmpty()

    val selectedMode: String?
        get() = entityCard?.selectedMode
}

data class DashboardEntityCardUiState(
    val entityId: String,
    val kind: DashboardCardKind,
    val variant: CardVariant,
    val isOn: Boolean? = null,
    val value: Double? = null,
    val unit: String? = null,
    val percentage: Int? = null,
    val modes: List<String> = emptyList(),
    val selectedMode: String? = null,
    val canOpen: Boolean = true,
    val canClose: Boolean = true,
    val canStop: Boolean = true,
    val light: DashboardLightState? = null,
    val climate: DashboardClimateState? = null,
    val speedStep: Double = 1.0,
    val deviceClass: String? = null,
    val reportedState: String = "",
    val commandPhase: DashboardCommandPhase = DashboardCommandPhase.Idle,
    val canRetry: Boolean = false,
    /** When the device last changed state (Unix seconds), for "On for 2 h" and "Open · 5 min". */
    val changedAtEpochSeconds: Long? = null,
)

/** A device the Add sheet can offer. */
data class DashboardEntityCandidate(
    val entityId: String,
    val title: String,
    val domain: String,
    val areaId: String?,
    val areaName: String?,
    val deviceType: String = "Sensors",
    val isAdvanced: Boolean = false,
    val isGroup: Boolean = false,
    val deviceClass: String? = null,
)

internal data class CardActionState(
    val status: CardActionStatus = CardActionStatus.Idle,
    val message: String? = null,
    val phase: DashboardCommandPhase = DashboardCommandPhase.Idle,
    val canRetry: Boolean = false,
)

@OptIn(ExperimentalUuidApi::class)
internal fun newDashboardId(): String = Uuid.random().toString()

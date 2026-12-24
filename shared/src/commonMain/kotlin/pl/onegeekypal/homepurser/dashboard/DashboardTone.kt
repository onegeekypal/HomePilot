package pl.onegeekypal.homepurser.dashboard

/** What a colour means (DESIGN.md colour roles). Each platform maps a role to its own tokens. */
enum class ToneRole { Primary, Lights, Heating, Secure, Attention, Neutral }

/** A role, and whether the surface is filled with it (active) or stays a quiet card. */
data class CardTone(
    val role: ToneRole,
    val filled: Boolean,
)

private val SAFETY_DEVICE_CLASSES = setOf("smoke", "gas", "moisture", "safety")

/** The colour meaning of a device's current state. A failed command never leaves a tile filled. */
fun DashboardCard.tone(): CardTone {
    val tone = stateTone()
    return if (actionStatus == CardActionStatus.Failed) tone.copy(filled = false) else tone
}

private fun DashboardCard.stateTone(): CardTone {
    val on = isOn == true
    return when (kind) {
        DashboardCardKind.Light -> {
            CardTone(ToneRole.Lights, on)
        }

        DashboardCardKind.Climate -> {
            climateTone()
        }

        DashboardCardKind.Lock -> {
            when (entityCard?.reportedState) {
                "locked" -> CardTone(ToneRole.Secure, false)
                "unlocked" -> CardTone(ToneRole.Attention, true)
                "jammed" -> CardTone(ToneRole.Attention, false)
                else -> CardTone(ToneRole.Neutral, false)
            }
        }

        DashboardCardKind.BinarySensor -> {
            val safety = on && entityCard?.deviceClass in SAFETY_DEVICE_CLASSES
            CardTone(if (safety) ToneRole.Attention else ToneRole.Primary, on)
        }

        DashboardCardKind.Toggle, DashboardCardKind.Fan, DashboardCardKind.Cover -> {
            CardTone(ToneRole.Primary, on)
        }

        DashboardCardKind.Sensor -> {
            CardTone(ToneRole.Primary, false)
        }

        DashboardCardKind.Unsupported, DashboardCardKind.Unavailable -> {
            CardTone(ToneRole.Neutral, false)
        }
    }
}

private fun DashboardCard.climateTone(): CardTone {
    val mode = selectedMode ?: entityCard?.reportedState.orEmpty()
    val cooling = mode == "cool" || entityCard?.climate?.activity?.contains("cool") == true
    return CardTone(
        role = if (cooling) ToneRole.Primary else ToneRole.Heating,
        filled = mode.isNotEmpty() && mode != "off",
    )
}

/** The default tone of a category's status chip. */
fun DashboardCategory.tone(isActive: Boolean): CardTone =
    CardTone(
        role =
            when (this) {
                DashboardCategory.Lights -> ToneRole.Lights
                DashboardCategory.Climate -> ToneRole.Heating
                DashboardCategory.Security -> ToneRole.Secure
                DashboardCategory.Blinds, DashboardCategory.Switches -> ToneRole.Primary
            },
        filled = isActive,
    )

/** Security is red only for an unlocked or jammed lock; another unlocked state is not shown as secure. */
internal fun securityChipTone(
    lockStates: List<String>,
    openCount: Int,
): CardTone =
    when {
        lockStates.any { it == "unlocked" || it == "jammed" } -> CardTone(ToneRole.Attention, true)
        lockStates.any { it != "locked" } -> CardTone(ToneRole.Neutral, true)
        openCount > 0 -> CardTone(ToneRole.Primary, true)
        else -> CardTone(ToneRole.Secure, false)
    }

package pl.onegeekypal.homepurser.dashboard

import kotlin.test.Test
import kotlin.test.assertEquals

class DashboardToneTest {
    private fun card(
        kind: DashboardCardKind,
        isOn: Boolean? = null,
        state: String = "",
        deviceClass: String? = null,
        actionStatus: CardActionStatus = CardActionStatus.Idle,
    ) = DashboardCard(
        itemId = "item",
        title = "Device",
        displayState = state,
        entityCard =
            DashboardEntityCardUiState(
                entityId = "domain.device",
                kind = kind,
                variant = CardVariant.Status,
                isOn = isOn,
                deviceClass = deviceClass,
                reportedState = state,
            ),
        actionStatus = actionStatus,
    )

    @Test
    fun lightsAreAmberAndFillWhenOn() {
        assertEquals(CardTone(ToneRole.Lights, true), card(DashboardCardKind.Light, isOn = true).tone())
        assertEquals(CardTone(ToneRole.Lights, false), card(DashboardCardKind.Light, isOn = false).tone())
    }

    @Test
    fun climateIsOrangeUnlessCooling() {
        assertEquals(CardTone(ToneRole.Heating, true), card(DashboardCardKind.Climate, state = "heat").tone())
        assertEquals(CardTone(ToneRole.Primary, true), card(DashboardCardKind.Climate, state = "cool").tone())
        assertEquals(CardTone(ToneRole.Heating, false), card(DashboardCardKind.Climate, state = "off").tone())
    }

    @Test
    fun onlyAnUnlockedLockFillsRed() {
        fun tone(state: String) = card(DashboardCardKind.Lock, state = state).tone()
        assertEquals(CardTone(ToneRole.Secure, false), tone("locked"))
        assertEquals(CardTone(ToneRole.Attention, true), tone("unlocked"))
        assertEquals(CardTone(ToneRole.Attention, false), tone("jammed"))
        assertEquals(CardTone(ToneRole.Neutral, false), tone("locking"))
    }

    @Test
    fun otherActiveDevicesAreBlue() {
        for (kind in listOf(DashboardCardKind.Toggle, DashboardCardKind.Fan, DashboardCardKind.Cover)) {
            assertEquals(CardTone(ToneRole.Primary, true), card(kind, isOn = true).tone())
            assertEquals(CardTone(ToneRole.Primary, false), card(kind, isOn = false).tone())
        }
        assertEquals(CardTone(ToneRole.Primary, false), card(DashboardCardKind.Sensor).tone())
    }

    @Test
    fun activeSafetySensorsAreRed() {
        for (deviceClass in listOf("smoke", "gas", "moisture", "safety")) {
            val active = card(DashboardCardKind.BinarySensor, isOn = true, deviceClass = deviceClass)
            assertEquals(CardTone(ToneRole.Attention, true), active.tone())
        }
        val door = card(DashboardCardKind.BinarySensor, isOn = true, deviceClass = "door")
        assertEquals(CardTone(ToneRole.Primary, true), door.tone())
    }

    @Test
    fun unavailableIsNeutralAndAFailedCommandNeverFills() {
        assertEquals(CardTone(ToneRole.Neutral, false), card(DashboardCardKind.Unavailable).tone())
        val failed = card(DashboardCardKind.Light, isOn = true, actionStatus = CardActionStatus.Failed)
        assertEquals(CardTone(ToneRole.Lights, false), failed.tone())
    }

    @Test
    fun securityChipIsRedOnlyForUnlockedOrJammed() {
        assertEquals(CardTone(ToneRole.Secure, false), securityChipTone(listOf("locked"), 0))
        assertEquals(CardTone(ToneRole.Attention, true), securityChipTone(listOf("locked", "jammed"), 0))
        assertEquals(CardTone(ToneRole.Neutral, true), securityChipTone(listOf("locking"), 0))
        assertEquals(CardTone(ToneRole.Primary, true), securityChipTone(listOf("locked"), 1))
    }
}

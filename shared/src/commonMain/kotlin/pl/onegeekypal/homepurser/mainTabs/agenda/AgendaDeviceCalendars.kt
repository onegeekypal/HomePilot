package pl.onegeekypal.homepurser.mainTabs.agenda

/**
 * A calendar on the device itself (EventKit on iOS, the Calendar Provider on Android).
 * Its [id] is the platform's calendar identifier and is what device events carry as
 * `entityId`, so show/hide works the same way as for Home Assistant calendars.
 */
data class DeviceCalendar(
    val id: String,
    val title: String,
    val colorHex: String,
)

/**
 * The days the platform should load device events for, both ends inclusive. Published by
 * [AgendaViewModel.deviceEventWindow] whenever the view or date changes; the platform
 * reads its calendars for it and hands the result to [AgendaViewModel.setDeviceEvents].
 */
data class DeviceEventWindow(
    val start: AgendaDay,
    val end: AgendaDay,
)

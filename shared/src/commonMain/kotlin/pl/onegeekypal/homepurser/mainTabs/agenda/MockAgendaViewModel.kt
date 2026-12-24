package pl.onegeekypal.homepurser.mainTabs.agenda

/**
 * Mock [AgendaViewModel] used exclusively for SwiftUI Previews and Compose Previews.
 *
 * Passes `null` for the repository so no network calls are made during preview rendering.
 * The agenda will display an empty state, which is appropriate for design-time previews.
 */
class MockAgendaViewModel : AgendaViewModel(repository = null)

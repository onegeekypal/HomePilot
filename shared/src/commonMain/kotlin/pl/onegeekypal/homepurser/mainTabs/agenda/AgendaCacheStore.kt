package pl.onegeekypal.homepurser.mainTabs.agenda

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import pl.onegeekypal.homepurser.store.FastTextFileStore
import pl.onegeekypal.homepurser.store.cache
import pl.onegeekypal.homepurser.store.files

@Serializable
internal data class AgendaCache(
    val entries: List<CachedAgendaWindow> = emptyList(),
)

@Serializable
internal data class CachedAgendaWindow(
    val connectionId: String,
    val modeKey: String,
    val anchorDate: String,
    val windowStart: String,
    val windowEnd: String,
    val fetchedAtEpochMillis: Long,
    val calendarEntityIds: List<String>,
    val todoEntityIds: List<String>,
    val items: List<CachedAgendaItem>,
)

@Serializable
internal data class CachedAgendaItem(
    val kind: String,
    val id: String,
    val title: String,
    val description: String,
    val year: Int,
    val month: Int,
    val day: Int,
    val startHour: Int = 0,
    val startMinute: Int = 0,
    val endHour: Int = 0,
    val endMinute: Int = 0,
    val dueHour: Int = 0,
    val dueMinute: Int = 0,
    val isAllDay: Boolean = false,
    val hasDueDate: Boolean = true,
    val isCompleted: Boolean = false,
    val isOverdue: Boolean = false,
    val colorHex: String = "#4A90D9",
    val entityId: String = "",
    val uid: String? = null,
)

internal object AgendaCacheStore {
    private const val MAX_ENTRIES = 12
    private val mutex = Mutex()

    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

    private fun path(connectionId: String): String? {
        require(connectionId.matches(Regex("[A-Za-z0-9_-]+")))
        val root = cache ?: files ?: return null
        return "$root/agenda_cache_$connectionId.json"
    }

    suspend fun load(connectionId: String): AgendaCache {
        val primary = path(connectionId)
        val primaryText = primary?.let { FastTextFileStore.readText(it) }
        if (primaryText != null) {
            return runCatching { json.decodeFromString<AgendaCache>(primaryText) }.getOrElse { AgendaCache() }
        }

        return AgendaCache()
    }

    suspend fun saveWindow(window: CachedAgendaWindow) =
        mutex.withLock {
            val current = load(window.connectionId)
            val nextEntries =
                listOf(window) +
                    current.entries.filterNot {
                        it.connectionId == window.connectionId &&
                            it.modeKey == window.modeKey &&
                            it.anchorDate == window.anchorDate
                    }
            path(window.connectionId)?.let {
                FastTextFileStore.writeText(
                    it,
                    json.encodeToString(AgendaCache(entries = nextEntries.take(MAX_ENTRIES))),
                )
            }
        }

    suspend fun clearConnection(connectionId: String) =
        mutex.withLock {
            val target = checkNotNull(path(connectionId)) { "Cache storage is unavailable" }
            FastTextFileStore.delete(target)
            check(FastTextFileStore.readText(target) == null) { "Agenda cache deletion could not be verified" }
        }
}

internal fun AgendaItem.toCachedAgendaItem(): CachedAgendaItem =
    when (this) {
        is AgendaItem.Event -> {
            CachedAgendaItem(
                kind = "event",
                id = id,
                title = title,
                description = description,
                year = year,
                month = month,
                day = day,
                startHour = startHour,
                startMinute = startMinute,
                endHour = endHour,
                endMinute = endMinute,
                isAllDay = isAllDay,
                colorHex = colorHex,
                entityId = entityId,
            )
        }

        is AgendaItem.Todo -> {
            CachedAgendaItem(
                kind = "todo",
                id = id,
                title = title,
                description = description,
                year = year,
                month = month,
                day = day,
                dueHour = dueHour,
                dueMinute = dueMinute,
                isAllDay = isAllDay,
                hasDueDate = hasDueDate,
                isCompleted = isCompleted,
                isOverdue = isOverdue,
                colorHex = colorHex,
                entityId = entityId,
                uid = uid,
            )
        }
    }

internal fun CachedAgendaItem.toAgendaItem(): AgendaItem? =
    when (kind) {
        "event" -> {
            AgendaItem.Event(
                id = id,
                title = title,
                description = description,
                year = year,
                month = month,
                day = day,
                startHour = startHour,
                startMinute = startMinute,
                endHour = endHour,
                endMinute = endMinute,
                isAllDay = isAllDay,
                colorHex = colorHex,
                entityId = entityId,
            )
        }

        "todo" -> {
            AgendaItem.Todo(
                id = id,
                title = title,
                description = description,
                year = year,
                month = month,
                day = day,
                dueHour = dueHour,
                dueMinute = dueMinute,
                isAllDay = isAllDay,
                hasDueDate = hasDueDate,
                isCompleted = isCompleted,
                isOverdue = isOverdue,
                colorHex = colorHex,
                entityId = entityId,
                uid = uid,
            )
        }

        else -> {
            null
        }
    }

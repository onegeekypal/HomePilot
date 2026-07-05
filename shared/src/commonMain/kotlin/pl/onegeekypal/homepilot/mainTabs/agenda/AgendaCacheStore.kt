package pl.onegeekypal.homepilot.mainTabs.agenda

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import pl.onegeekypal.homepilot.store.FastTextFileStore
import pl.onegeekypal.homepilot.store.cache
import pl.onegeekypal.homepilot.store.files

@Serializable
internal data class AgendaCache(
    val entries: List<CachedAgendaWindow> = emptyList(),
)

@Serializable
internal data class CachedAgendaWindow(
    val serverId: String,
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
    private const val FILE_NAME = "agenda_cache.json"

    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

    private val primaryPath: String?
        get() = cache?.let { "$it/$FILE_NAME" } ?: files?.let { "$it/$FILE_NAME" }

    private val legacyPath: String?
        get() = files?.let { "$it/$FILE_NAME" }

    suspend fun load(): AgendaCache {
        val primary = primaryPath
        val primaryText = primary?.let { FastTextFileStore.readText(it) }
        if (primaryText != null) {
            return runCatching { json.decodeFromString<AgendaCache>(primaryText) }.getOrElse { AgendaCache() }
        }

        val legacy = legacyPath
        val legacyText = legacy?.takeIf { it != primary }?.let { FastTextFileStore.readText(it) }
        if (legacyText != null) {
            val cache = runCatching { json.decodeFromString<AgendaCache>(legacyText) }.getOrElse { AgendaCache() }
            primary?.let { FastTextFileStore.writeText(it, json.encodeToString(cache)) }
            return cache
        }

        return AgendaCache()
    }

    suspend fun saveWindow(window: CachedAgendaWindow) {
        val current = load()
        val nextEntries =
            listOf(window) +
                current.entries.filterNot {
                    it.serverId == window.serverId &&
                        it.modeKey == window.modeKey &&
                        it.anchorDate == window.anchorDate
                }
        primaryPath?.let {
            FastTextFileStore.writeText(it, json.encodeToString(AgendaCache(entries = nextEntries.take(MAX_ENTRIES))))
        }
    }

    suspend fun clearServer(serverId: String) {
        val current = load()
        val next = AgendaCache(entries = current.entries.filterNot { it.serverId == serverId })
        primaryPath?.let { FastTextFileStore.writeText(it, json.encodeToString(next)) }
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

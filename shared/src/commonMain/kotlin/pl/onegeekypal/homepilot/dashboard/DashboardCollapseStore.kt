package pl.onegeekypal.homepilot.dashboard

import io.github.xxfast.kstore.KStore
import io.github.xxfast.kstore.file.storeOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.files.Path
import kotlinx.serialization.Serializable
import pl.onegeekypal.homepilot.store.files

@Serializable
internal data class DashboardCollapseDocument(
    val collapsedKeys: Set<String> = emptySet(),
)

internal class DashboardCollapseStore(
    private val store: KStore<DashboardCollapseDocument>? =
        files?.let { storeOf(file = Path("$it/dashboard_collapse_preferences.json")) },
) {
    private val mutex = Mutex()
    private var memoryDocument = DashboardCollapseDocument()

    suspend fun isCollapsed(
        instanceId: String,
        dashboardId: String,
        blockId: String,
    ): Boolean = mutex.withLock { key(instanceId, dashboardId, blockId) in load().collapsedKeys }

    suspend fun setCollapsed(
        instanceId: String,
        dashboardId: String,
        blockId: String,
        collapsed: Boolean,
    ) {
        mutex.withLock {
            val current = load()
            val key = key(instanceId, dashboardId, blockId)
            val updated =
                current.copy(
                    collapsedKeys =
                        if (collapsed) current.collapsedKeys + key else current.collapsedKeys - key,
                )
            memoryDocument = updated
            store?.set(updated)
        }
    }

    private suspend fun load(): DashboardCollapseDocument = store?.get() ?: memoryDocument

    private fun key(
        instanceId: String,
        dashboardId: String,
        blockId: String,
    ): String = "$instanceId::$dashboardId::$blockId"
}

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
        files?.let { storeOf(file = Path("$it/dashboard_connection_collapse_v1.json")) },
) {
    private val mutex = Mutex()
    private var memoryDocument = DashboardCollapseDocument()

    suspend fun isCollapsed(
        connectionId: String,
        dashboardId: String,
        blockId: String,
    ): Boolean =
        mutex.withLock {
            key(connectionId, dashboardId, blockId) in load().collapsedKeys
        }

    suspend fun setCollapsed(
        connectionId: String,
        dashboardId: String,
        blockId: String,
        collapsed: Boolean,
    ) {
        mutex.withLock {
            val current = load()
            val key = key(connectionId, dashboardId, blockId)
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
        connectionId: String,
        dashboardId: String,
        blockId: String,
    ): String = "$connectionId::$dashboardId::$blockId"
}

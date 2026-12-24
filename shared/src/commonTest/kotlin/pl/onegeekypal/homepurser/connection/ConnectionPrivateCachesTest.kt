package pl.onegeekypal.homepurser.connection

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import pl.onegeekypal.homepurser.auth.HAOAuthToken
import pl.onegeekypal.homepurser.discovery.DiscoveredServer
import pl.onegeekypal.homepurser.homeassistant.ActiveConnectionOwner
import pl.onegeekypal.homepurser.homeassistant.HomeAssistantRepository
import pl.onegeekypal.homepurser.homeassistant.dataModels.CurrentUser
import pl.onegeekypal.homepurser.homeassistant.withConnectionOwner
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaCache
import pl.onegeekypal.homepurser.mainTabs.agenda.CachedAgendaWindow
import pl.onegeekypal.homepurser.profile.ProfileCache
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConnectionPrivateCachesTest {
    internal class Files : ConnectionFiles {
        val values = mutableMapOf<String, String>()
        var failRead = false
        var failWrite = false
        var failAfterWrite = false
        var failAcknowledgement = false
        var onWrite: (String, String) -> Unit = { _, _ -> }

        override fun read(name: String): String? {
            check(!failRead) { "test read failure" }
            return values[name]
        }

        override fun writeAtomic(
            name: String,
            value: String,
        ) {
            onWrite(name, value)
            check(!failWrite && !(failAcknowledgement && "\"connectionIds\":[]" in value)) { "test write failure" }
            values[name] = value
            check(!failAfterWrite) { "test ambiguous write" }
        }

        override fun delete(name: String) {
            values.remove(name)
        }
    }

    private class Secrets : ConnectionSecrets {
        private val values = mutableMapOf<String, String>()

        override fun read(key: String): String? = values[key]

        override fun put(
            key: String,
            value: String,
        ): Boolean {
            values[key] = value
            return true
        }

        override fun delete(key: String): Boolean {
            values.remove(key)
            return true
        }
    }

    internal class Fixture {
        val files = Files()
        val profileFiles = mutableMapOf<String, String>()
        val agendas = mutableMapOf<String, AgendaCache>()
        val profileAttempts = mutableListOf<String>()
        val agendaAttempts = mutableListOf<String>()
        var profileRoot: String? = "/cache"
        var failProfile = false
        var silentlyKeepProfile = false
        var failAgenda = false
        var cancelAgenda = false
        var beforeAgendaWrite: suspend () -> Unit = {}
        var beforeAgendaDelete: suspend () -> Unit = {}
        val profile =
            ProfileCache(
                root = { profileRoot },
                readText = { profileFiles[it] },
                writeText = { path, value -> profileFiles[path] = value },
                deleteFile = {
                    profileAttempts += it
                    check(!failProfile) { "test profile deletion failure" }
                    if (!silentlyKeepProfile) profileFiles.remove(it)
                },
            )

        fun coordinator(): ConnectionPrivateCaches =
            ConnectionPrivateCaches(
                files,
                profile,
                readAgenda = { agendas[it] ?: AgendaCache() },
                writeAgenda = {
                    beforeAgendaWrite()
                    agendas[it.connectionId] = AgendaCache(listOf(it))
                },
                deleteAgenda = {
                    agendaAttempts += it
                    beforeAgendaDelete()
                    if (cancelAgenda) throw CancellationException("test interrupted cleanup")
                    check(!failAgenda) { "test agenda deletion failure" }
                    agendas.remove(it)
                },
            )

        suspend fun seed(
            caches: ConnectionPrivateCaches,
            id: String = "a",
        ) {
            caches.saveProfile(id, CurrentUser("user-$id", "Name $id"), null)
            caches.saveAgenda(window(id))
        }
    }

    companion object {
        const val INTENT = "connections/cache-cleanup.json"

        internal fun window(id: String) =
            CachedAgendaWindow(
                id,
                "WEEK",
                "2026-11-24",
                "2026-11-24",
                "2026-11-30",
                1,
                emptyList(),
                emptyList(),
                emptyList(),
            )
    }

    @Test
    fun bothDeletionFailuresStayRetryableAcrossRestartWithoutCatalogMembership() =
        runTest {
            val f = Fixture()
            val caches = f.coordinator()
            f.seed(caches)
            caches.prepareCleanup("a")
            f.failProfile = true
            f.failAgenda = true
            assertTrue(caches.retryPending())
            assertEquals(1, f.profileAttempts.size)
            assertEquals(listOf("a"), f.agendaAttempts)
            val restarted = f.coordinator()
            assertNull(restarted.loadProfile("a"))
            assertTrue(restarted.loadAgenda("a").entries.isEmpty())
            restarted.saveProfile("a", CurrentUser("new", "Blocked"), null)
            restarted.saveAgenda(window("a"))
            assertTrue(
                f.profileFiles.values
                    .single()
                    .contains("Name a"),
            )
            f.failProfile = false
            f.failAgenda = false
            assertFalse(restarted.retryPending())
            assertTrue(f.profileFiles.isEmpty())
            assertTrue(f.agendas.isEmpty())
            assertFalse(f.coordinator().retryPending())
        }

    @Test
    fun partialDeletionAcknowledgementFailureAndCrashRecoveryAreIdempotent() =
        runTest {
            val f = Fixture()
            val caches = f.coordinator()
            f.seed(caches)
            caches.prepareCleanup("a")
            f.failAgenda = true
            assertTrue(caches.retryPending())
            assertTrue(f.profileFiles.isEmpty())
            assertTrue(f.agendas.isNotEmpty())
            f.failAgenda = false
            f.files.failAcknowledgement = true
            val restarted = f.coordinator()
            assertTrue(restarted.retryPending())
            assertTrue(f.agendas.isEmpty())
            assertTrue(restarted.cleanupPending.value)
            f.files.failAcknowledgement = false
            assertFalse(f.coordinator().retryPending())
        }

    @Test
    fun failedOrAmbiguousPrepareNeverAllowsPendingCacheAccess() =
        runTest {
            val f = Fixture()
            val caches = f.coordinator()
            f.seed(caches)
            f.files.failWrite = true
            assertFailsWith<IllegalStateException> { caches.prepareCleanup("a") }
            assertNull(caches.loadProfile("a"))
            f.files.failWrite = false
            f.files.failAfterWrite = true
            assertFailsWith<IllegalStateException> { caches.prepareCleanup("a") }
            assertNull(f.coordinator().loadProfile("a"))
            f.files.failAfterWrite = false
            assertFalse(caches.retryPending())
            assertTrue(f.profileFiles.isEmpty())
        }

    @Test
    fun unreadableOrInvalidIntentBlocksAllHydrationAndWritesWithoutReplacingIt() =
        runTest {
            val f = Fixture()
            f.seed(f.coordinator())
            for (document in listOf(
                "{broken",
                "{}",
                """{"schemaVersion":2,"connectionIds":[]}""",
                """{"schemaVersion":1,"connectionIds":["../escape"]}""",
            )) {
                f.files.values[INTENT] = document
                val caches = f.coordinator()
                assertNull(caches.loadProfile("a"))
                assertTrue(caches.loadAgenda("a").entries.isEmpty())
                caches.saveProfile("a", CurrentUser("new", "Blocked"), null)
                caches.saveAgenda(window("b"))
                assertTrue(caches.retryPending())
                assertEquals(document, f.files.values[INTENT])
                assertTrue(
                    f.profileFiles.values
                        .single()
                        .contains("Name a"),
                )
                assertTrue("b" !in f.agendas)
            }
            f.files.values.remove(INTENT)
            f.files.failRead = true
            val unavailable = f.coordinator()
            assertNull(unavailable.loadProfile("a"))
            assertTrue(unavailable.cleanupPending.value)
            f.files.failRead = false
            assertFalse(unavailable.retryPending())
        }

    @Test
    fun silentDeleteFailureAndUnavailableRootCannotAcknowledgeCleanup() =
        runTest {
            val f = Fixture()
            val caches = f.coordinator()
            f.seed(caches)
            caches.prepareCleanup("a")
            f.silentlyKeepProfile = true
            assertTrue(caches.retryPending())
            f.silentlyKeepProfile = false
            f.profileRoot = null
            assertTrue(caches.retryPending())
            f.profileRoot = "/cache"
            assertFalse(caches.retryPending())
        }

    @Test
    fun multiplePendingTargetsDoNotTouchOtherAccountsOrLayouts() =
        runTest {
            val f = Fixture()
            val caches = f.coordinator()
            for (id in listOf("a", "b", "c")) f.seed(caches, id)
            f.files.values["dashboards/layout.json"] = "retained layout"
            caches.prepareCleanup("a")
            caches.prepareCleanup("b")
            assertFalse(caches.retryPending())
            assertEquals("Name c", caches.loadProfile("c")?.currentUser?.name)
            assertEquals(setOf("c"), f.agendas.keys)
            assertEquals("retained layout", f.files.values["dashboards/layout.json"])
        }

    @Test
    fun interruptedDeletionRetainsIntentForRestartAndRetry() =
        runTest {
            val f = Fixture()
            val caches = f.coordinator()
            f.seed(caches)
            caches.prepareCleanup("a")
            f.cancelAgenda = true
            assertFailsWith<CancellationException> { caches.retryPending() }
            assertTrue(caches.cleanupPending.value)
            assertNull(f.coordinator().loadProfile("a"))
            f.cancelAgenda = false
            assertFalse(f.coordinator().retryPending())
        }

    @Test
    fun physicalWriteCompletesBeforeSignOutDeletionAndOldWritersCannotRecreateEitherCache() =
        runTest {
            val f = Fixture()
            val caches = f.coordinator()
            val sessionMutex = Mutex()
            val old = ActiveConnectionOwner("a", 1)
            var current: ActiveConnectionOwner? = old
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            f.beforeAgendaWrite = {
                started.complete(Unit)
                release.await()
            }
            val writing =
                async {
                    withConnectionOwner(sessionMutex, { current }, old) {
                        f.seed(caches)
                    }
                }
            started.await()
            val ending =
                async {
                    sessionMutex.withLock {
                        caches.prepareCleanup("a")
                        current = null
                    }
                    caches.retryPending()
                }
            release.complete(Unit)
            writing.await()
            assertFalse(ending.await())
            assertNull(withConnectionOwner(sessionMutex, { current }, old) { f.seed(caches) })
            assertTrue(f.profileFiles.isEmpty())
            assertTrue(f.agendas.isEmpty())
        }

    @Test
    fun newActivationOfSameConnectionIsBlockedUntilCleanupAndOldGenerationRemainsRejected() =
        runTest {
            val f = Fixture()
            val caches = f.coordinator()
            val mutex = Mutex()
            val old = ActiveConnectionOwner("a", 1)
            var current: ActiveConnectionOwner? = old
            f.seed(caches)
            mutex.withLock {
                caches.prepareCleanup("a")
                current = ActiveConnectionOwner("b", 2)
                current = ActiveConnectionOwner("a", 3)
            }
            val replacement = current!!
            assertNull(withConnectionOwner(mutex, { current }, old) { f.seed(caches) })
            withConnectionOwner(mutex, { current }, replacement) {
                assertNull(caches.loadProfile("a"))
                caches.saveProfile("a", CurrentUser("new", "Blocked"), null)
                caches.saveAgenda(window("a"))
            }
            assertTrue(
                f.profileFiles.values
                    .single()
                    .contains("Name a"),
            )
            assertFalse(caches.retryPending())
            withConnectionOwner(mutex, { current }, replacement) { f.seed(caches) }
            assertEquals("Name a", caches.loadProfile("a")?.currentUser?.name)
            assertNull(withConnectionOwner(mutex, { current }, old) { f.seed(caches) })
        }

    @Test
    fun removalPreparesIntentBeforeCatalogCommitAndRestartExposesRetryWithNoConnections() =
        runTest {
            val f = Fixture()
            val caches = f.coordinator()
            val runtime = RuntimeConnectionStore(ConnectionStore(f.files, ConnectionCredentialStore(Secrets())))
            val saved =
                runtime
                    .configure(
                        DiscoveredServer("ha", "Home", "ha.example", 443, emptyList(), true),
                        HAOAuthToken("fake-access", "Bearer", 3600, "fake-refresh"),
                        "https://client.example/",
                        accountId = "user",
                        accountName = "User",
                    ).session
            f.seed(caches, saved.connectionId.value)
            f.files.onWrite = { name, _ ->
                if (name == "connections/catalog.json") {
                    assertTrue(
                        f.files.values[INTENT]
                            .orEmpty()
                            .contains(saved.connectionId.value),
                    )
                }
            }
            f.failProfile = true
            val repository =
                HomeAssistantRepository(backgroundScope, runtime, skipSessionRestore = true, privateCaches = caches)
            val result = repository.endConnection(saved.connectionId.value, true)
            assertTrue(result.contains("Cached data cleanup is pending"))
            assertTrue(runtime.snapshot().connections.isEmpty())
            assertTrue(repository.cacheCleanupPending.value)
            val restarted =
                HomeAssistantRepository(
                    backgroundScope,
                    runtime,
                    skipSessionRestore = true,
                    privateCaches = f.coordinator(),
                )
            restarted.reloadConnections()
            assertTrue(restarted.savedConnections.value.isEmpty())
            assertTrue(restarted.cacheCleanupPending.value)
            f.failProfile = false
            restarted.retryCacheCleanup()
            assertFalse(restarted.cacheCleanupPending.value)
            assertTrue(f.profileFiles.isEmpty())
        }

    @Test
    fun failedIntentPersistenceDoesNotRemoveCatalogOrProtectedGrant() =
        runTest {
            for (ambiguous in listOf(false, true)) {
                val f = Fixture()
                val caches = f.coordinator()
                val store = ConnectionStore(f.files, ConnectionCredentialStore(Secrets()))
                val runtime = RuntimeConnectionStore(store)
                val saved =
                    runtime
                        .configure(
                            DiscoveredServer("ha", "Home", "ha.example", 443, emptyList(), true),
                            HAOAuthToken("fake-access", "Bearer", 3600, "fake-refresh"),
                            "https://client.example/",
                            accountId = "user",
                            accountName = "User",
                        ).session
                f.files.failWrite = !ambiguous
                f.files.failAfterWrite = ambiguous
                val repository =
                    HomeAssistantRepository(
                        backgroundScope,
                        runtime,
                        skipSessionRestore = true,
                        privateCaches = caches,
                    )
                assertFailsWith<IllegalStateException> { repository.endConnection(saved.connectionId.value, true) }
                f.files.failWrite = false
                f.files.failAfterWrite = false
                assertEquals(listOf(saved.connectionId), store.load().connections.map { it.id })
                assertEquals(saved.grant, store.readGrant(saved.connectionId))
                assertNull(runtime.selected())
                assertFalse(
                    repository.securityNotice.value
                        .orEmpty()
                        .contains("Removed locally"),
                )
            }
        }
}

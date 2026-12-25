package pl.onegeekypal.homepurser.connection

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import pl.onegeekypal.homepurser.auth.HAOAuthRepository
import pl.onegeekypal.homepurser.auth.HAOAuthToken
import pl.onegeekypal.homepurser.auth.oauthHttpClient
import pl.onegeekypal.homepurser.discovery.DiscoveredServer
import pl.onegeekypal.homepurser.homeassistant.HomeAssistantRepository
import pl.onegeekypal.homepurser.homeassistant.dataModels.CurrentUser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConnectionStoreTest {
    private class Files : ConnectionFiles {
        val values = mutableMapOf<String, String>()
        var failCatalogWrite = false
        var failAfterCatalogWrite = false

        override fun read(name: String): String? = values[name]

        override fun writeAtomic(
            name: String,
            value: String,
        ) {
            if (failCatalogWrite && name.endsWith("catalog.json")) throw ConnectionStorageException("write failed")
            values[name] = value
            if (failAfterCatalogWrite &&
                name.endsWith("catalog.json")
            ) {
                throw ConnectionStorageException("ambiguous write")
            }
        }

        override fun delete(name: String) {
            values.remove(name)
        }
    }

    private class Secrets : ConnectionSecrets {
        val values = mutableMapOf<String, String>()
        var failWrite = false
        var failDelete = false

        override fun put(
            key: String,
            value: String,
        ): Boolean {
            if (failWrite) return false
            values[key] = value
            return true
        }

        override fun read(key: String): String? = values[key]

        override fun delete(key: String): Boolean {
            if (failDelete) return false
            values.remove(key)
            return true
        }
    }

    private fun record(
        id: String,
        ref: GrantReference,
    ) = ConnectionRecord(
        ConnectionId(id),
        id,
        listOf(
            RouteRecord(
                RouteId("local"),
                RouteRole.LOCAL,
                "http://ha:8123",
                "http://ha:8123",
                HttpConsent("http://ha:8123", 1),
            ),
            RouteRecord(RouteId("remote"), RouteRole.REMOTE, "https://ha.example:443", "https://ha.example:443"),
        ),
        RouteId("local"),
        ref,
        accountId = id,
        accountName = id,
    )

    private fun grant(
        id: String,
        ref: GrantReference,
    ) = ConnectionGrant(
        ConnectionId(id),
        ref.epoch,
        ref.revision,
        "https://client/",
        "access-$id",
        "refresh-$id",
        "Bearer",
    )

    @Test
    fun accountsOnSameServerHaveDistinctSecretsAndOneGrantEach() =
        runTest {
            val files = Files()
            val secrets = Secrets()
            val store = ConnectionStore(files, ConnectionCredentialStore(secrets))
            val ref = GrantReference("epoch", 0)
            val a = record("a", ref)
            val b = record("b", ref)
            store.commit(
                0,
                ConnectionCatalog(revision = 1, selectedConnectionId = a.id, connections = listOf(a)),
                grant("a", ref),
            )
            store.commit(
                1,
                ConnectionCatalog(revision = 2, selectedConnectionId = a.id, connections = listOf(a, b)),
                grant("b", ref),
            )
            assertEquals(2, secrets.values.size)
            assertEquals("refresh-a", store.readGrant(a.id)?.refreshToken)
            assertEquals("refresh-b", store.readGrant(b.id)?.refreshToken)
            assertTrue(a.routes.all { it.permitsCredentials() })
            assertFalse(
                a.routes
                    .first()
                    .copy(httpConsent = null)
                    .permitsCredentials(),
            )
            assertFalse(
                a.routes
                    .first()
                    .copy(endpoint = "http://other:8123")
                    .permitsCredentials(),
            )
        }

    @Test
    fun ambiguousSuccessfulWriteReturnsCommittedReceipt() =
        runTest {
            val files = Files().apply { failAfterCatalogWrite = true }
            val secrets = Secrets()
            val store = ConnectionStore(files, ConnectionCredentialStore(secrets))
            val ref = GrantReference("epoch", 0)
            val result =
                store.commit(
                    0,
                    ConnectionCatalog(revision = 1, connections = listOf(record("a", ref))),
                    grant("a", ref),
                )
            assertFalse(result.cleanupPending)
            assertEquals("refresh-a", store.readGrant(ConnectionId("a"))?.refreshToken)
        }

    @Test
    fun rollbackCleanupFailureSurvivesRestartAndBlocksMutationsUntilRetry() =
        runTest {
            val files = Files().apply { failCatalogWrite = true }
            val secrets = Secrets()
            val store = ConnectionStore(files, ConnectionCredentialStore(secrets))
            val ref = GrantReference("epoch", 0)
            assertFailsWith<ConnectionStorageException> {
                store.commit(
                    0,
                    ConnectionCatalog(revision = 1, connections = listOf(record("a", ref))),
                    grant("a", ref),
                )
            }
            secrets.failDelete = true
            val restarted = ConnectionStore(files, ConnectionCredentialStore(secrets))
            assertTrue(restarted.load().connections.isEmpty())
            assertTrue(restarted.cleanupPending.value)
            assertFailsWith<ConnectionStorageException> { restarted.commit(0, ConnectionCatalog(revision = 1)) }
            assertTrue(files.values.containsKey("connections/journal.json"))
            secrets.failDelete = false
            assertFalse(restarted.retryCleanup())
            assertTrue(secrets.values.isEmpty())
            assertFalse(restarted.cleanupPending.value)
        }

    @Test
    fun replacingAuthorizationCapturesOnlyTheSupersededRefreshGrant() =
        runTest {
            val runtime = RuntimeConnectionStore(ConnectionStore(Files(), ConnectionCredentialStore(Secrets())))
            val server = DiscoveredServer("ha", "Home", "ha.example", 443, emptyList(), true)
            val first =
                runtime.configure(
                    server,
                    HAOAuthToken("a", "Bearer", 3600, "r1"),
                    "https://client/",
                    null,
                    "user",
                    "User",
                )
            assertNull(first.superseded)
            val next =
                runtime.configure(
                    server,
                    HAOAuthToken("b", "Bearer", 3600, "r2"),
                    "https://client/",
                    null,
                    "user",
                    "User",
                )
            assertEquals("r1", next.superseded?.refreshToken)
            assertEquals("r2", runtime.selected()?.grant?.refreshToken)
            assertEquals(first.session.connectionId, next.session.connectionId)
            val same =
                runtime.configure(
                    server,
                    HAOAuthToken("c", "Bearer", 3600, "r2"),
                    "https://client/",
                    null,
                    "user",
                    "User",
                )
            assertNull(same.superseded)
            val other =
                runtime.configure(
                    server,
                    HAOAuthToken("d", "Bearer", 3600, "r3"),
                    "https://client/",
                    null,
                    "other",
                    "Other",
                )
            assertNull(other.superseded)
        }

    @Test
    fun remoteRevocationTimeoutCannotSkipLocalSignOutAndCacheCleanup() =
        runTest {
            val runtime = RuntimeConnectionStore(ConnectionStore(Files(), ConnectionCredentialStore(Secrets())))
            val server = DiscoveredServer("ha", "Home", "ha.example", 443, emptyList(), true)
            val saved =
                runtime
                    .configure(
                        server,
                        HAOAuthToken("a", "Bearer", 3600, "refresh"),
                        "https://client/",
                        null,
                        "user",
                        "User",
                    ).session
            var cleared = false
            val client =
                oauthHttpClient(
                    MockEngine {
                        assertTrue(cleared)
                        delay(10_000)
                        respond("", HttpStatusCode.OK)
                    },
                )
            try {
                val repository = HomeAssistantRepository(backgroundScope, runtime, HAOAuthRepository(client), true)
                val result = repository.endConnection(saved.connectionId.value, false) { cleared = true }
                assertTrue(cleared)
                assertNull(runtime.grant(saved.connectionId))
                assertTrue(result.contains("could not be confirmed"))
                assertEquals(result, repository.securityNotice.value)
            } finally {
                client.close()
            }
        }

    @Test
    fun failedCatalogCommitRollsBackNewSecretOnRestart() =
        runTest {
            val files = Files()
            val secrets = Secrets()
            val ref = GrantReference("epoch", 0)
            val store = ConnectionStore(files, ConnectionCredentialStore(secrets))
            files.failCatalogWrite = true
            assertFailsWith<ConnectionStorageException> {
                store.commit(
                    0,
                    ConnectionCatalog(revision = 1, connections = listOf(record("a", ref))),
                    grant("a", ref),
                )
            }
            files.failCatalogWrite = false
            val restarted = ConnectionStore(files, ConnectionCredentialStore(secrets))
            assertEquals(0, restarted.load().revision)
            assertTrue(secrets.values.isEmpty())
            assertEquals(0, restarted.load().revision)
        }

    @Test
    fun failedSecretWriteNeverPublishesCatalog() =
        runTest {
            val files = Files()
            val secrets = Secrets().apply { failWrite = true }
            val store = ConnectionStore(files, ConnectionCredentialStore(secrets))
            val ref = GrantReference("epoch", 0)
            assertFailsWith<ConnectionStorageException> {
                store.commit(
                    0,
                    ConnectionCatalog(revision = 1, connections = listOf(record("a", ref))),
                    grant("a", ref),
                )
            }
            assertEquals(0, store.load().revision)
        }

    @Test
    fun failedDeletionKeepsJournalUntilRetry() =
        runTest {
            val files = Files()
            val secrets = Secrets()
            val store = ConnectionStore(files, ConnectionCredentialStore(secrets))
            val ref = GrantReference("epoch", 0)
            val item = record("a", ref)
            store.commit(0, ConnectionCatalog(revision = 1, connections = listOf(item)), grant("a", ref))
            secrets.failDelete = true
            assertTrue(store.commit(1, ConnectionCatalog(revision = 2)).cleanupPending)
            assertTrue(files.values.keys.any { it.endsWith("journal.json") })
            assertEquals(2, store.load().revision)
            secrets.failDelete = false
            assertEquals(2, store.load().revision)
            assertNull(store.readGrant(item.id))
            assertTrue(secrets.values.isEmpty())
        }

    @Test
    fun corruptOrNewerCatalogIsNotReplaced() =
        runTest {
            val files = Files()
            val store = ConnectionStore(files, ConnectionCredentialStore(Secrets()))
            for (value in listOf(
                "{broken",
                "{}",
                "{\"schemaVersion\":2}",
                "{\"schemaVersion\":1,\"legacyMigrationComplete\":true}",
            )) {
                files.values["connections/catalog.json"] = value
                assertFailsWith<ConnectionStorageException> { store.load() }
                assertEquals(value, files.values["connections/catalog.json"])
            }
        }

    @Test
    fun runtimeRefreshCasKeepsRotatedGrantAndRejectsStaleRevision() =
        runTest {
            val files = Files()
            val secrets = Secrets()
            val store = ConnectionStore(files, ConnectionCredentialStore(secrets))
            val runtime = RuntimeConnectionStore(store)
            val server = DiscoveredServer("server", "Home", "ha.example", 443, emptyList(), true)
            val original =
                runtime
                    .configure(
                        server,
                        HAOAuthToken("a", "Bearer", 3600, "refresh"),
                        "https://client/",
                        accountId = "user",
                        accountName = "User",
                    ).session
            val updated = runtime.updateGrant(original, HAOAuthToken("b", "Bearer", 3600))
            assertEquals("refresh", updated?.grant?.refreshToken)
            assertEquals("https://client/", updated?.grant?.clientId)
            assertEquals("b", runtime.selected()?.grant?.accessToken)
            assertNull(runtime.updateGrant(original, HAOAuthToken("stale", "Bearer", 3600)))
            assertEquals("b", runtime.selected()?.grant?.accessToken)
        }

    @Test
    fun oldSingleSlotCredentialsAreNeitherRestoredNorDeleted() =
        runTest {
            val files = Files()
            val secrets =
                Secrets().apply {
                    values["ha_session_access_token"] = "old-access"
                    values["ha_session_refresh_token"] = "old-refresh"
                }
            val before = secrets.values.toMap()
            val runtime = RuntimeConnectionStore(ConnectionStore(files, ConnectionCredentialStore(secrets)))
            assertNull(runtime.selected())
            assertTrue(runtime.snapshot().connections.isEmpty())
            assertEquals(before, secrets.values)
            assertTrue(files.values.isEmpty())
        }

    @Test
    fun initialHttpAuthorizationStillRequiresExactConsent() =
        runTest {
            val runtime = RuntimeConnectionStore(ConnectionStore(Files(), ConnectionCredentialStore(Secrets())))
            val server = DiscoveredServer("server", "Home", "ha.local", 8123, emptyList(), false)
            val token = HAOAuthToken("access", "Bearer", 3600, "refresh")
            for (consent in listOf(null, "http://other.local:8123")) {
                assertFailsWith<ConnectionStorageException> {
                    runtime.configure(server, token, "https://client/", consent, "user", "User")
                }
            }
            assertTrue(runtime.snapshot().connections.isEmpty())
            val session =
                runtime
                    .configure(
                        server,
                        token,
                        "https://client/",
                        "http://ha.local:8123",
                        "user",
                        "User",
                    ).session
            assertEquals(session.connectionId, runtime.selected()?.connectionId)
            runtime.signOut(session.connectionId)
            assertNull(runtime.selected())
        }

    @Test
    fun twoAddressesUseOneGrantAndRemovingRouteDoesNotSignOut() =
        runTest {
            val secrets = Secrets()
            val store = ConnectionStore(Files(), ConnectionCredentialStore(secrets))
            val runtime =
                RuntimeConnectionStore(
                    store,
                )
            val session =
                runtime
                    .configure(
                        DiscoveredServer("server", "Home", "ha.example", 443, emptyList(), true),
                        HAOAuthToken("a", "Bearer", 3600, "refresh"),
                        "https://client/",
                        accountId = "user",
                        accountName = "User",
                    ).session
            val local =
                runtime.addApprovedRoute(
                    session.connectionId,
                    "http://ha.local:8123",
                    RouteRole.LOCAL,
                    true,
                    GrantReference(session.grant.epoch, session.grant.revision),
                    "user",
                    "user",
                    "User",
                )
            runtime.select(session.connectionId, local.id)
            assertEquals("refresh", runtime.selected()?.grant?.refreshToken)
            assertEquals(session.grant.epoch, runtime.selected()?.grant?.epoch)
            assertEquals(1, secrets.values.size)
            runtime.removeRoute(session.connectionId, local.id)
            assertNull(runtime.selected())
            assertEquals("refresh", runtime.grant(session.connectionId)?.refreshToken)
            assertEquals(1, secrets.values.size)
        }

    @Test
    fun expiredGrantRefreshesThroughApprovedAddressBeforeCandidateProbe() =
        runTest {
            // Ktor's mock engine uses real dispatchers; keep the deadline on real time too.
            withContext(Dispatchers.Default) {
                val runtime = RuntimeConnectionStore(ConnectionStore(Files(), ConnectionCredentialStore(Secrets())))
                val session =
                    runtime
                        .configure(
                            DiscoveredServer("ha", "Home", "old.example", 443, emptyList(), true),
                            HAOAuthToken("expired", "Bearer", 0, "refresh"),
                            "https://client.example/",
                            accountId = "user",
                            accountName = "User",
                        ).session
                var refreshHost = ""
                var probeToken = ""
                val client =
                    oauthHttpClient(
                        MockEngine { request ->
                            refreshHost = request.url.host
                            respond(
                                """{"access_token":"fresh","token_type":"Bearer","expires_in":3600}""",
                                HttpStatusCode.OK,
                                headersOf(HttpHeaders.ContentType, "application/json"),
                            )
                        },
                    )
                try {
                    val repository =
                        HomeAssistantRepository(
                            CoroutineScope(backgroundScope.coroutineContext + Dispatchers.Default),
                            runtime,
                            HAOAuthRepository(client),
                            true,
                            routeProbe = { candidate, token ->
                                assertEquals("new.example", candidate.host)
                                probeToken = token
                                CurrentUser("user", "Updated user")
                            },
                        )
                    repository.addConnectionRoute(session.connectionId.value, "https://new.example", false, false)
                    assertEquals("old.example", refreshHost)
                    assertEquals("fresh", probeToken)
                    val record = runtime.snapshot().connections.single()
                    assertEquals(2, record.routes.size)
                    assertEquals("Updated user", record.accountName)
                } finally {
                    client.close()
                }
            }
        }

    @Test
    fun grantChangeDuringProbeRejectsRouteAndIdentityUpdate() =
        runTest {
            val runtime = RuntimeConnectionStore(ConnectionStore(Files(), ConnectionCredentialStore(Secrets())))
            val session =
                runtime
                    .configure(
                        DiscoveredServer("ha", "Home", "old.example", 443, emptyList(), true),
                        HAOAuthToken("fresh", "Bearer", 3600, "refresh"),
                        "https://client.example/",
                        accountId = "user",
                        accountName = "Original",
                    ).session
            val repository =
                HomeAssistantRepository(
                    backgroundScope,
                    runtime,
                    skipSessionRestore = true,
                    routeProbe = { _, _ ->
                        runtime.updateGrant(session, HAOAuthToken("newer", "Bearer", 3600, "refresh"))
                        CurrentUser("user", "Stale name")
                    },
                )
            assertFailsWith<IllegalStateException> {
                repository.addConnectionRoute(session.connectionId.value, "https://new.example", false, false)
            }
            val record = runtime.snapshot().connections.single()
            assertEquals(1, record.routes.size)
            assertEquals("Original", record.accountName)
        }

    @Test
    fun signOutDuringProbeDoesNotRestoreOrAddAddress() =
        runTest {
            val runtime = RuntimeConnectionStore(ConnectionStore(Files(), ConnectionCredentialStore(Secrets())))
            val session =
                runtime
                    .configure(
                        DiscoveredServer("ha", "Home", "old.example", 443, emptyList(), true),
                        HAOAuthToken("fresh", "Bearer", 3600, "refresh"),
                        "https://client.example/",
                        accountId = "user",
                        accountName = "Original",
                    ).session
            val repository =
                HomeAssistantRepository(
                    backgroundScope,
                    runtime,
                    skipSessionRestore = true,
                    routeProbe = { _, _ ->
                        runtime.signOut(session.connectionId)
                        CurrentUser("user", "Stale")
                    },
                )
            assertFailsWith<IllegalStateException> {
                repository.addConnectionRoute(session.connectionId.value, "https://new.example", false, false)
            }
            val record = runtime.snapshot().connections.single()
            assertEquals(1, record.routes.size)
            assertEquals("Original", record.accountName)
            assertNull(record.grant)
        }

    @Test
    fun unconsentedHttpDoesNotProbeOrRefresh() =
        runTest {
            val runtime = RuntimeConnectionStore(ConnectionStore(Files(), ConnectionCredentialStore(Secrets())))
            val session =
                runtime
                    .configure(
                        DiscoveredServer("ha", "Home", "old.example", 443, emptyList(), true),
                        HAOAuthToken("expired", "Bearer", 0, "refresh"),
                        "https://client.example/",
                        accountId = "user",
                        accountName = "Original",
                    ).session
            var probed = false
            val repository =
                HomeAssistantRepository(
                    backgroundScope,
                    runtime,
                    skipSessionRestore = true,
                    routeProbe = { _, _ ->
                        probed = true
                        CurrentUser("user", "User")
                    },
                )
            assertFailsWith<IllegalArgumentException> {
                repository.addConnectionRoute(session.connectionId.value, "http://new.local:8123", true, false)
            }
            assertFalse(probed)
            assertEquals(
                1,
                runtime
                    .snapshot()
                    .connections
                    .single()
                    .routes.size,
            )
        }

    @Test
    fun unapprovedHttpDoesNotChangeCatalogOrExposeSelectedGrant() =
        runTest {
            val store = ConnectionStore(Files(), ConnectionCredentialStore(Secrets()))
            val runtime =
                RuntimeConnectionStore(
                    store,
                )
            val session =
                runtime
                    .configure(
                        DiscoveredServer("server", "Home", "ha.example", 443, emptyList(), true),
                        HAOAuthToken("a", "Bearer", 3600, "refresh"),
                        "https://client/",
                        accountId = "user",
                        accountName = "User",
                    ).session
            val before = runtime.snapshot()
            assertFailsWith<IllegalArgumentException> {
                runtime.addApprovedRoute(
                    session.connectionId,
                    "http://ha.local:8123",
                    RouteRole.LOCAL,
                    false,
                    GrantReference(session.grant.epoch, session.grant.revision),
                    "user",
                    "user",
                    "User",
                )
            }
            assertEquals(before, runtime.snapshot())
            assertTrue(runtime.selected()?.server?.isSecure == true)
        }

    @Test
    fun reauthenticationSameAccountAndAddressPreservesConnectionIdentity() =
        runTest {
            val secrets = Secrets()
            val store = ConnectionStore(Files(), ConnectionCredentialStore(secrets))
            val runtime =
                RuntimeConnectionStore(
                    store,
                )
            val server = DiscoveredServer("server", "Home", "ha.example", 443, emptyList(), true)
            val first =
                runtime
                    .configure(
                        server,
                        HAOAuthToken("a", "Bearer", 3600, "r1"),
                        "https://client/",
                        accountId = "user-a",
                        accountName = "Alex",
                    ).session
            runtime.signOut(first.connectionId)
            val replacement =
                runtime
                    .configure(
                        server,
                        HAOAuthToken("b", "Bearer", 3600, "r2"),
                        "https://client/",
                        accountId = "user-a",
                        accountName = "Alex",
                    ).session
            assertEquals(first.connectionId, replacement.connectionId)
            assertEquals(1, runtime.snapshot().connections.size)
            val other =
                runtime
                    .configure(
                        server,
                        HAOAuthToken("c", "Bearer", 3600, "r3"),
                        "https://client/",
                        accountId = "user-b",
                        accountName = "Sam",
                    ).session
            assertFalse(other.connectionId == first.connectionId)
            assertEquals(2, runtime.snapshot().connections.size)
            assertEquals(2, secrets.values.size)
        }

    @Test
    fun removedConnectionCannotBeResurrectedByLateRefresh() =
        runTest {
            val store = ConnectionStore(Files(), ConnectionCredentialStore(Secrets()))
            val runtime =
                RuntimeConnectionStore(
                    store,
                )
            val session =
                runtime
                    .configure(
                        DiscoveredServer("server", "Home", "ha.example", 443, emptyList(), true),
                        HAOAuthToken("a", "Bearer", 3600, "refresh"),
                        "https://client/",
                        accountId = "user",
                        accountName = "User",
                    ).session
            runtime.remove(session.connectionId)
            assertNull(runtime.updateGrant(session, HAOAuthToken("late", "Bearer", 3600)))
            assertTrue(runtime.snapshot().connections.isEmpty())
            assertNull(runtime.snapshot().selectedConnectionId)
        }
}

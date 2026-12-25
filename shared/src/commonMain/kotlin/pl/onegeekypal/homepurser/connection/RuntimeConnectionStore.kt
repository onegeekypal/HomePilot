package pl.onegeekypal.homepurser.connection

import io.ktor.http.Url
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.onegeekypal.homepurser.auth.HAOAuthToken
import pl.onegeekypal.homepurser.auth.SecureOAuthCrypto
import pl.onegeekypal.homepurser.discovery.DiscoveredServer
import pl.onegeekypal.homepurser.homeassistant.homeAssistantBaseUrl
import pl.onegeekypal.homepurser.store.currentEpochMs

internal data class RuntimeSession(
    val connectionId: ConnectionId,
    val routeId: RouteId,
    val server: DiscoveredServer,
    val grant: ConnectionGrant,
)

internal data class RouteApprovalContext(
    val record: ConnectionRecord,
    val session: RuntimeSession,
)

internal class SupersededAuthorization(
    val server: DiscoveredServer,
    val refreshToken: String,
) {
    override fun toString(): String = "SupersededAuthorization(<redacted>)"
}

internal data class RuntimeConfiguration(
    val session: RuntimeSession,
    val superseded: SupersededAuthorization?,
)

internal class EndedConnection(
    val record: ConnectionRecord,
    val grant: ConnectionGrant?,
    val cleanupPending: Boolean,
) {
    override fun toString(): String = "EndedConnection(<redacted>)"
}

/** Serializes connection and grant mutations through one catalog. */
internal class RuntimeConnectionStore(
    private val store: ConnectionStore,
) {
    val cleanupPending = store.cleanupPending
    private val mutex = Mutex()
    private val closedEpochs = mutableSetOf<GrantEpochKey>()

    private suspend fun catalog(): ConnectionCatalog = store.load()

    suspend fun retryCleanup(): Boolean = mutex.withLock { store.retryCleanup() }

    private fun newId(): String =
        SecureOAuthCrypto.randomBytes(16).joinToString("") {
            (it.toInt() and 255).toString(16).padStart(2, '0')
        }

    suspend fun snapshot(): ConnectionCatalog = mutex.withLock { catalog() }

    suspend fun grant(id: ConnectionId): ConnectionGrant? =
        mutex.withLock {
            catalog()
            store.readGrant(id)?.takeUnless { GrantEpochKey(id, it.epoch) in closedEpochs }
        }

    /** Snapshot the account, grant and an already approved refresh destination together. */
    suspend fun routeApprovalContext(id: ConnectionId): RouteApprovalContext =
        mutex.withLock {
            val record = catalog().connections.firstOrNull { it.id == id } ?: error("Connection not found")
            val grant = store.readGrant(id) ?: error("Sign in before adding another address")
            check(GrantEpochKey(id, grant.epoch) !in closedEpochs) { "Sign-in is closing" }
            val route =
                record.routes
                    .filter { it.permitsCredentials() && validEndpoint(it.endpoint) }
                    .sortedWith(compareBy({ it.id != record.selectedRouteId }, { !it.endpoint.startsWith("https://") }))
                    .firstOrNull() ?: error("No approved address is available for refresh")
            val url = Url(route.endpoint)
            val server =
                DiscoveredServer(
                    id.value,
                    record.displayName,
                    url.host,
                    url.port,
                    emptyList(),
                    url.protocol.name == "https",
                )
            RouteApprovalContext(record, RuntimeSession(id, route.id, server, grant))
        }

    /** Capture the latest credential and delete under the same lock used by updateGrant. */
    suspend fun endConnection(
        id: ConnectionId,
        remove: Boolean,
        prepareCleanup: suspend () -> Unit = {},
        closeEpoch: suspend (String) -> Unit,
    ): EndedConnection =
        mutex.withLock {
            val current = catalog()
            val record = current.connections.firstOrNull { it.id == id } ?: error("Connection not found")
            record.grant?.let {
                closedEpochs.add(GrantEpochKey(id, it.epoch))
                closeEpoch(it.epoch)
            }
            val grant = store.readGrant(id)
            prepareCleanup()
            val result =
                if (remove) {
                    store.commit(
                        current.revision,
                        current.copy(
                            revision = current.revision + 1,
                            selectedConnectionId = current.selectedConnectionId.takeUnless { it == id },
                            connections = current.connections.filterNot { it.id == id },
                        ),
                    )
                } else {
                    signOutFrom(current, id)
                }
            EndedConnection(record, grant, result.cleanupPending)
        }

    suspend fun select(
        id: ConnectionId,
        routeId: RouteId,
    ) = mutex.withLock {
        val current = catalog()
        val record = current.connections.firstOrNull { it.id == id } ?: error("Connection not found")
        val route = record.routes.firstOrNull { it.id == routeId } ?: error("Address not found")
        require(route.permitsCredentials() && validEndpoint(route.endpoint)) { "Address requires approval" }
        store.commit(
            current.revision,
            current.copy(
                revision = current.revision + 1,
                selectedConnectionId = id,
                connections = current.connections.map { if (it.id == id) it.copy(selectedRouteId = routeId) else it },
            ),
        )
    }

    suspend fun rename(
        id: ConnectionId,
        name: String,
    ) = mutex.withLock {
        require(name.isNotBlank() && name.length <= 100) { "Enter a connection name" }
        val current = catalog()
        require(current.connections.any { it.id == id }) { "Connection not found" }
        store.commit(
            current.revision,
            current.copy(
                revision = current.revision + 1,
                connections = current.connections.map { if (it.id == id) it.copy(displayName = name.trim()) else it },
            ),
        )
    }

    /** Caller must obtain explicit destination approval BEFORE probing this endpoint. */
    suspend fun addApprovedRoute(
        id: ConnectionId,
        endpoint: String,
        role: RouteRole,
        httpConsent: Boolean,
        expectedGrant: GrantReference,
        expectedAccountId: String,
        verifiedAccountId: String,
        verifiedAccountName: String,
    ): RouteRecord =
        mutex.withLock {
            currentCoroutineContext().ensureActive()
            require(validEndpoint(endpoint)) { "Enter a root HTTP or HTTPS address" }
            require(endpoint.startsWith("https://") || httpConsent) { "Unencrypted address approval required" }
            val current = catalog()
            val record = current.connections.firstOrNull { it.id == id } ?: error("Connection not found")
            check(record.grant == expectedGrant && GrantEpochKey(id, expectedGrant.epoch) !in closedEpochs) {
                "Sign-in changed; try again"
            }
            check(record.accountId == expectedAccountId && verifiedAccountId == expectedAccountId) {
                "Account changed; try again"
            }
            require(record.routes.none { it.endpoint == endpoint }) { "Address already saved" }
            val route =
                RouteRecord(
                    RouteId(newId()),
                    role,
                    endpoint,
                    endpoint,
                    if (endpoint.startsWith("http://")) HttpConsent(endpoint, 1) else null,
                )
            store.commit(
                current.revision,
                current.copy(
                    revision = current.revision + 1,
                    connections =
                        current.connections.map {
                            if (it.id ==
                                id
                            ) {
                                it.copy(routes = it.routes + route, accountName = verifiedAccountName)
                            } else {
                                it
                            }
                        },
                ),
            )
            route
        }

    suspend fun approveRoute(
        id: ConnectionId,
        routeId: RouteId,
        httpConsent: Boolean,
    ) = mutex.withLock {
        val current = catalog()
        val record = current.connections.firstOrNull { it.id == id } ?: error("Connection not found")
        val route = record.routes.firstOrNull { it.id == routeId } ?: error("Address not found")
        require(validEndpoint(route.endpoint) && (route.endpoint.startsWith("https://") || httpConsent)) {
            "Address approval required"
        }
        store.commit(
            current.revision,
            current.copy(
                revision = current.revision + 1,
                connections =
                    current.connections.map { connection ->
                        if (connection.id != id) {
                            connection
                        } else {
                            connection.copy(
                                routes =
                                    connection.routes.map {
                                        if (it.id != routeId) {
                                            it
                                        } else {
                                            it.copy(
                                                approvedEndpoint = it.endpoint,
                                                httpConsent =
                                                    if (it.endpoint.startsWith(
                                                            "http://",
                                                        )
                                                    ) {
                                                        HttpConsent(it.endpoint, 1)
                                                    } else {
                                                        null
                                                    },
                                            )
                                        }
                                    },
                            )
                        }
                    },
            ),
        )
    }

    suspend fun removeRoute(
        id: ConnectionId,
        routeId: RouteId,
    ) = mutex.withLock {
        val current = catalog()
        val record = current.connections.firstOrNull { it.id == id } ?: error("Connection not found")
        require(record.routes.any { it.id == routeId }) { "Address not found" }
        store.commit(
            current.revision,
            current.copy(
                revision = current.revision + 1,
                connections =
                    current.connections.map {
                        if (it.id != id) {
                            it
                        } else {
                            it.copy(
                                routes = it.routes.filterNot { route -> route.id == routeId },
                                selectedRouteId = it.selectedRouteId.takeUnless { selected -> selected == routeId },
                            )
                        }
                    },
            ),
        )
    }

    suspend fun remove(id: ConnectionId): CatalogCommitResult =
        mutex.withLock {
            val current = catalog()
            store.commit(
                current.revision,
                current.copy(
                    revision = current.revision + 1,
                    selectedConnectionId = current.selectedConnectionId.takeUnless { it == id },
                    connections = current.connections.filterNot { it.id == id },
                ),
            )
        }

    suspend fun selected(): RuntimeSession? =
        mutex.withLock {
            val catalog = catalog()
            val record =
                catalog.connections.firstOrNull { it.id == catalog.selectedConnectionId } ?: return@withLock null
            val route = record.routes.firstOrNull { it.id == record.selectedRouteId } ?: return@withLock null
            if (!route.permitsCredentials() || !validEndpoint(route.endpoint)) return@withLock null
            val grant = store.readGrant(record.id) ?: return@withLock null
            if (GrantEpochKey(record.id, grant.epoch) in closedEpochs) return@withLock null
            val url = Url(route.endpoint)
            val server =
                DiscoveredServer(
                    id = record.id.value,
                    name = record.displayName,
                    host = url.host,
                    port = url.port,
                    addresses = emptyList(),
                    isSecure = url.protocol.name == "https",
                )
            RuntimeSession(record.id, route.id, server, grant)
        }

    /** Commits only an identity-confirmed authorization with explicit HTTP consent. */
    suspend fun configure(
        server: DiscoveredServer,
        token: HAOAuthToken,
        originalClientId: String,
        approvedHttpEndpoint: String? = null,
        accountId: String,
        accountName: String,
    ): RuntimeConfiguration =
        mutex.withLock {
            val catalog = catalog()
            val endpoint = homeAssistantBaseUrl(server.host, server.port, server.isSecure)
            require(originalClientId.isNotBlank() && accountId.isNotBlank() && accountName.isNotBlank()) {
                "Confirmed authorization identity is required"
            }
            if (!validEndpoint(endpoint) || (!server.isSecure && approvedHttpEndpoint != endpoint)) {
                throw ConnectionStorageException("Endpoint requires security approval")
            }
            val existing =
                catalog.connections.firstOrNull { record ->
                    record.accountId == accountId &&
                        record.routes.any { it.endpoint == endpoint && it.permitsCredentials() }
                }
            val id = existing?.id ?: ConnectionId(newId())
            val previousGrant = existing?.let { store.readGrant(it.id) }
            val superseded =
                previousGrant
                    ?.refreshToken
                    ?.takeIf {
                        it.isNotBlank() && it != token.refreshToken
                    }?.let { refresh ->
                        val route =
                            requireNotNull(existing)
                                .routes
                                .filter { it.permitsCredentials() }
                                .sortedBy { !it.endpoint.startsWith("https://") }
                                .first()
                        val url = Url(route.endpoint)
                        SupersededAuthorization(
                            server.copy(host = url.host, port = url.port, isSecure = url.protocol.name == "https"),
                            refresh,
                        )
                    }
            val routeId = existing?.routes?.firstOrNull { it.endpoint == endpoint }?.id ?: RouteId(newId())
            val ref = GrantReference(newId(), 0)
            val now = currentEpochMs()
            val grant =
                ConnectionGrant(
                    id,
                    ref.epoch,
                    ref.revision,
                    originalClientId,
                    token.accessToken,
                    token.refreshToken,
                    token.tokenType,
                    receivedAtEpochMs = now,
                    expiresAtEpochMs = token.expiresIn?.let { now + it.toLong() * 1_000L },
                )
            val created =
                ConnectionRecord(
                    id = id,
                    displayName = server.name ?: server.host,
                    routes =
                        listOf(
                            RouteRecord(
                                routeId,
                                if (server.isSecure) RouteRole.REMOTE else RouteRole.LOCAL,
                                endpoint,
                                endpoint,
                                if (server.isSecure) null else HttpConsent(endpoint, 1),
                            ),
                        ),
                    selectedRouteId = routeId,
                    grant = ref,
                    accountId = accountId,
                    accountName = accountName,
                )
            val record =
                existing?.copy(grant = ref, selectedRouteId = routeId, accountId = accountId, accountName = accountName)
                    ?: created
            store.commit(
                catalog.revision,
                catalog.copy(
                    revision = catalog.revision + 1,
                    selectedConnectionId = id,
                    connections =
                        if (existing ==
                            null
                        ) {
                            catalog.connections + record
                        } else {
                            catalog.connections.map { if (it.id == id) record else it }
                        },
                ),
                grant,
            )
            RuntimeConfiguration(RuntimeSession(id, routeId, server, grant), superseded)
        }

    suspend fun updateGrant(
        expected: RuntimeSession,
        token: HAOAuthToken,
    ): RuntimeSession? =
        mutex.withLock {
            val catalog = catalog()
            val record = catalog.connections.firstOrNull { it.id == expected.connectionId } ?: return@withLock null
            val ref = record.grant ?: return@withLock null
            if (GrantEpochKey(record.id, ref.epoch) in closedEpochs) return@withLock null
            if (ref.epoch != expected.grant.epoch || ref.revision != expected.grant.revision) return@withLock null
            val nextRef = ref.copy(revision = ref.revision + 1)
            val now = currentEpochMs()
            val nextGrant =
                expected.grant.copy(
                    revision = nextRef.revision,
                    accessToken = token.accessToken,
                    refreshToken = token.refreshToken ?: expected.grant.refreshToken,
                    tokenType = token.tokenType,
                    receivedAtEpochMs = now,
                    expiresAtEpochMs = token.expiresIn?.let { now + it.toLong() * 1_000L },
                )
            val nextRecord = record.copy(grant = nextRef)
            store.commit(
                catalog.revision,
                catalog.copy(
                    revision = catalog.revision + 1,
                    connections = catalog.connections.map { if (it.id == record.id) nextRecord else it },
                ),
                nextGrant,
            )
            expected.copy(grant = nextGrant)
        }

    suspend fun signOut(id: ConnectionId): CatalogCommitResult =
        mutex.withLock {
            val catalog = catalog()
            signOutFrom(catalog, id)
        }

    suspend fun invalidateGrant(expected: RuntimeSession): Boolean =
        mutex.withLock {
            val current = catalog()
            val ref = current.connections.firstOrNull { it.id == expected.connectionId }?.grant ?: return@withLock false
            if (ref.epoch != expected.grant.epoch || ref.revision != expected.grant.revision) return@withLock false
            signOutFrom(current, expected.connectionId)
            true
        }

    private suspend fun signOutFrom(
        catalog: ConnectionCatalog,
        id: ConnectionId,
    ): CatalogCommitResult {
        val record = catalog.connections.firstOrNull { it.id == id } ?: return CatalogCommitResult(false)
        if (record.grant == null) return CatalogCommitResult(false)
        return store.commit(
            catalog.revision,
            catalog.copy(
                revision = catalog.revision + 1,
                connections = catalog.connections.map { if (it.id == id) it.copy(grant = null) else it },
            ),
        )
    }

    private fun validEndpoint(value: String): Boolean {
        if (!value.matches(Regex("https?://(?:\\[[A-Za-z0-9:._%~-]+]|[A-Za-z0-9.-]+):[0-9]{1,5}"))) return false
        return try {
            val parsed = Url(value)
            parsed.host.isNotBlank() && parsed.port in 1..65535
        } catch (_: Exception) {
            false
        }
    }
}

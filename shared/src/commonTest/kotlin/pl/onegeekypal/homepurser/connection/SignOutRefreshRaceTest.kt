package pl.onegeekypal.homepurser.connection

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.forms.FormDataContent
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import pl.onegeekypal.homepurser.auth.HAOAuthRepository
import pl.onegeekypal.homepurser.auth.HAOAuthToken
import pl.onegeekypal.homepurser.auth.oauthHttpClient
import pl.onegeekypal.homepurser.discovery.DiscoveredServer
import pl.onegeekypal.homepurser.homeassistant.HomeAssistantRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SignOutRefreshRaceTest {
    private class Files : ConnectionFiles {
        private val values = mutableMapOf<String, String>()
        var failCatalog = false

        override fun read(name: String): String? = values[name]

        override fun writeAtomic(
            name: String,
            value: String,
        ) {
            if (failCatalog && name.endsWith("catalog.json")) throw ConnectionStorageException("test write failure")
            values[name] = value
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

    private class Fixture {
        val files = Files()
        val runtime = RuntimeConnectionStore(ConnectionStore(files, ConnectionCredentialStore(Secrets())))
        val server = DiscoveredServer("test", "Home", "ha.example", 443, emptyList(), true)
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val rotatedRevoked = CompletableDeferred<Unit>()
        val revocations = mutableListOf<String>()
        var rotated: String? = "r2"
        var loseResponse = false
        var rejectRevocation = false
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        private val client =
            oauthHttpClient(
                MockEngine { request ->
                    if (request.url.encodedPath == "/auth/token") {
                        started.complete(Unit)
                        release.await()
                        if (loseResponse) error("test lost response")
                        respond(
                            """{"access_token":"a2","token_type":"Bearer","expires_in":3600""" +
                                (rotated?.let { ""","refresh_token":"$it"}""" } ?: "}"),
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    } else {
                        val token = (request.body as FormDataContent).formData["token"]!!
                        revocations.add(token)
                        if (token == "r2") rotatedRevoked.complete(Unit)
                        respond("", if (rejectRevocation) HttpStatusCode.ServiceUnavailable else HttpStatusCode.OK)
                    }
                },
            )
        val repository = HomeAssistantRepository(scope, runtime, HAOAuthRepository(client), true)

        suspend fun save(refresh: String? = "r1"): RuntimeSession =
            runtime
                .configure(
                    server,
                    HAOAuthToken("a1", "Bearer", 3600, refresh),
                    "https://client.example/",
                    accountId = "user",
                    accountName = "User",
                ).session

        fun close() {
            scope.cancel()
            client.close()
        }
    }

    // MockEngine uses a real dispatcher: keep production deadlines on that clock too.
    private fun scenario(action: suspend CoroutineScope.(Fixture) -> Unit) =
        runTest {
            withContext(Dispatchers.Default) {
                val fixture = Fixture()
                try {
                    coroutineScope { action(fixture) }
                } finally {
                    fixture.close()
                }
            }
        }

    @Test
    fun rotationCommittedBeforeSignOutIsCapturedAtomically() =
        scenario { f ->
            val original = f.save()
            f.release.complete(Unit)
            f.repository.refreshSessionGrant(original)
            val result = f.repository.endConnection(original.connectionId.value, false)
            assertEquals(listOf("r2"), f.revocations)
            assertNull(f.runtime.grant(original.connectionId))
            assertTrue(result.contains("acknowledged"))
        }

    @Test
    fun responseAfterLocalDeletionIsRevokedForSignOutAndRemoval() =
        scenario { f ->
            for (remove in listOf(false, true)) {
                // Each scenario needs independent barriers/HTTP ownership.
                val target = if (!remove) f else Fixture()
                try {
                    val original = target.save()
                    val refreshing = async { target.repository.refreshSessionGrant(original) }
                    target.started.await()
                    val cleared = CompletableDeferred<Unit>()
                    val ending =
                        async {
                            target.repository.endConnection(
                                original.connectionId.value,
                                remove,
                            ) { cleared.complete(Unit) }
                        }
                    cleared.await()
                    assertNull(target.runtime.grant(original.connectionId))
                    target.release.complete(Unit)
                    assertNull(refreshing.await())
                    assertTrue(ending.await().contains("acknowledged"))
                    assertEquals(setOf("r1", "r2"), target.revocations.toSet())
                    assertEquals(
                        remove,
                        target.runtime
                            .snapshot()
                            .connections
                            .isEmpty(),
                    )
                } finally {
                    if (remove) target.close()
                }
            }
        }

    @Test
    fun lateRotationAfterForegroundDeadlineStillGetsCleanupAndCannotReplaceNewGrant() =
        scenario { f ->
            val original = f.save()
            val refreshing = async { f.repository.refreshSessionGrant(original) }
            f.started.await()
            val result = f.repository.endConnection(original.connectionId.value, false)
            assertTrue(result.contains("could not be confirmed"))
            val replacement = f.save("new-authorization")
            f.repository.clearSecurityNotice()
            f.release.complete(Unit)
            assertNull(refreshing.await())
            f.rotatedRevoked.await()
            assertEquals(replacement.grant, f.runtime.grant(original.connectionId))
            assertNull(f.repository.securityNotice.value)
            assertTrue("new-authorization" !in f.revocations)
        }

    @Test
    fun lostResponseNeverTurnsOldTokenAcknowledgementIntoConfirmedRevocation() =
        scenario { f ->
            val original = f.save()
            f.loseResponse = true
            val refreshing =
                async {
                    assertFailsWith<IllegalStateException> { f.repository.refreshSessionGrant(original) }
                }
            f.started.await()
            val cleared = CompletableDeferred<Unit>()
            val ending =
                async {
                    f.repository.endConnection(original.connectionId.value, false) { cleared.complete(Unit) }
                }
            cleared.await()
            f.release.complete(Unit)
            refreshing.await()
            assertTrue(ending.await().contains("could not be confirmed"))
            assertEquals(listOf("r1"), f.revocations)
        }

    @Test
    fun failedLocalDeletionStaysClosedAndRetryRevokesCapturedAndLateCredentials() =
        scenario { f ->
            val original = f.save()
            val refreshing = async { f.repository.refreshSessionGrant(original) }
            f.started.await()
            f.files.failCatalog = true
            assertFailsWith<ConnectionStorageException> {
                f.repository.endConnection(
                    original.connectionId.value,
                    false,
                )
            }
            assertNull(f.runtime.grant(original.connectionId))
            assertNull(f.runtime.selected())
            assertFalse(
                f.repository.securityNotice.value
                    .orEmpty()
                    .contains("Removed locally"),
            )
            assertNull(f.repository.refreshSessionGrant(original))
            f.release.complete(Unit)
            assertNull(refreshing.await())
            f.rotatedRevoked.await()
            f.files.failCatalog = false
            assertTrue(f.repository.endConnection(original.connectionId.value, false).contains("acknowledged"))
            assertTrue("r1" in f.revocations)
        }

    @Test
    fun unchangedRefreshTokenIsRevokedOnce() =
        scenario { f ->
            val original = f.save()
            f.rotated = null
            val refreshing = async { f.repository.refreshSessionGrant(original) }
            f.started.await()
            val cleared = CompletableDeferred<Unit>()
            val ending =
                async {
                    f.repository.endConnection(original.connectionId.value, false) { cleared.complete(Unit) }
                }
            cleared.await()
            f.release.complete(Unit)
            assertNull(refreshing.await())
            assertTrue(ending.await().contains("acknowledged"))
            assertEquals(listOf("r1"), f.revocations)
        }

    @Test
    fun persistenceFailureAfterIssuanceRetainsRotatedCredentialForSignOut() =
        scenario { f ->
            val original = f.save()
            f.files.failCatalog = true
            f.release.complete(Unit)
            assertNull(f.repository.refreshSessionGrant(original))
            f.files.failCatalog = false
            assertTrue(f.repository.endConnection(original.connectionId.value, false).contains("acknowledged"))
            assertEquals(setOf("r1", "r2"), f.revocations.toSet())
        }

    @Test
    fun canceledSignOutCallerDoesNotCancelLocalRemovalOrLateCleanup() =
        scenario { f ->
            val original = f.save()
            val refreshing = async { f.repository.refreshSessionGrant(original) }
            f.started.await()
            val cleared = CompletableDeferred<Unit>()
            val ending =
                async {
                    f.repository.endConnection(original.connectionId.value, false) { cleared.complete(Unit) }
                }
            cleared.await()
            ending.cancel()
            f.release.complete(Unit)
            assertNull(refreshing.await())
            f.rotatedRevoked.await()
            ending.join()
            assertNull(f.runtime.grant(original.connectionId))
        }

    @Test
    fun failedRevocationNeverReportsAcknowledgement() =
        scenario { f ->
            val original = f.save()
            f.rejectRevocation = true
            val result = f.repository.endConnection(original.connectionId.value, false)
            assertTrue(result.contains("could not be confirmed"))
            assertNull(f.runtime.grant(original.connectionId))
        }

    @Test
    fun accessOnlyGrantReportsLocalRemovalWithoutInventingRevocationAcknowledgement() =
        scenario { f ->
            val original = f.save(null)
            val result = f.repository.endConnection(original.connectionId.value, false)
            assertEquals("Local sign-in removed", result)
            assertTrue(f.revocations.isEmpty())
            assertNull(f.runtime.grant(original.connectionId))
        }
}

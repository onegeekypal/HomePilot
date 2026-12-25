package pl.onegeekypal.homepurser.homeassistant

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class HomeAssistantOverviewTransportTest {
    @Test
    fun unauthorizedRoutineIsNeverReplayedOrRefreshed() =
        runTest {
            var requests = 0
            var refreshes = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond("", HttpStatusCode.Unauthorized)
                    },
                ) { install(ContentNegotiation) { json(HAJson) } }
            val api =
                HomeAssistantRestApi(
                    "http://example.invalid",
                    tokenProvider = { error("Global token must not be read") },
                    onUnauthorized = {
                        refreshes++
                        true
                    },
                    clientProvided = client,
                )
            assertFailsWith<ResponseException> { api.callOverviewRoutine("test-only", "scene", "scene.test") }
            assertEquals(1, requests)
            assertEquals(0, refreshes)
            client.close()
        }

    @Test
    fun overviewRequestsDoNotFollowRedirects() =
        runTest {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond(
                            "",
                            HttpStatusCode.TemporaryRedirect,
                            headersOf(HttpHeaders.Location, "http://example.invalid/elsewhere"),
                        )
                    },
                ) { install(ContentNegotiation) { json(HAJson) } }
            val api = HomeAssistantRestApi("http://example.invalid", tokenProvider = { null }, clientProvided = client)
            val call = ServiceCall("light", "turn_on", buildJsonObject { put("entity_id", "light.test") })
            assertFailsWith<ResponseException> { api.callOverviewService("test-only", call) }
            assertEquals(1, requests)
            client.close()
        }

    @Test
    fun configUnitIsStrictAndUsesCapturedSession() =
        runTest {
            var responseBody = """{"unit_system":{"temperature":"°C"}}"""
            val client =
                HttpClient(
                    MockEngine {
                        respond(responseBody, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                    },
                ) { install(ContentNegotiation) { json(HAJson) } }
            val api =
                HomeAssistantRestApi("http://example.invalid", tokenProvider = {
                    error("Global token must not be read")
                }, clientProvided = client)
            assertEquals("°C", api.getOverviewTemperatureUnit("test-only"))
            responseBody = """{"unit_system":{"temperature":"K"}}"""
            assertEquals(null, api.getOverviewTemperatureUnit("test-only"))
            responseBody = """{"unit_system":{}}"""
            assertEquals(null, api.getOverviewTemperatureUnit("test-only"))
            client.close()
        }
}

package pl.onegeekypal.homepurser.homeassistant

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import pl.onegeekypal.homepurser.Logger
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityState
import pl.onegeekypal.homepurser.homeassistant.dataModels.HACalendarEvent
import pl.onegeekypal.homepurser.homeassistant.dataModels.HATodoItem

/**
 * Small REST client for Home Assistant. Accepts an externally provided [HttpClient] so it can
 * share one client with the WebSocket repository.
 *
 * **Token refresh & retry:**
 * Calls [onUnauthorized] on a 401 response. If it returns `true` (token was refreshed), the
 * original request is retried once with the fresh token supplied by [tokenProvider]. If the
 * refresh fails or the retry also returns 401, an exception is thrown to the caller.
 */
internal class HomeAssistantRestApi(
    private val baseUrl: String,
    /** Returns the current (possibly just-refreshed) Bearer token. */
    private val tokenProvider: () -> String?,
    /** Called on 401; returns `true` if a new token was obtained and the call should be retried. */
    private val onUnauthorized: (suspend () -> Boolean)? = null,
    clientProvided: HttpClient? = null,
    private val onUnauthorizedToken: (suspend (String?) -> Boolean)? = null,
) {
    private val client: HttpClient =
        clientProvided ?: HttpClient(provideHttpClientEngine()) {
            followRedirects = false
            install(ContentNegotiation) {
                json(HAJson)
            }
        }

    // Share the session's engine, but do not follow redirects or retry one-shot routines.
    private val overviewClient = client.config { followRedirects = false }

    private fun authHeader(): String =
        "Bearer ${requireNotNull(
            tokenProvider(),
        ) { "HomeAssistant token is required. Configure the client via the discovery flow." }}"

    // ── Public API ─────────────────────────────────────────────────────────

    suspend fun getStates(): List<EntityState> =
        retryOn401 { client.get("$baseUrl/api/states") { header("Authorization", authHeader()) } }
            .body()

    suspend fun getState(entityId: String): EntityState =
        retryOn401 { client.get("$baseUrl/api/states/$entityId") { header("Authorization", authHeader()) } }
            .body()

    suspend fun getOverviewServiceDescriptions(token: String): JsonArray {
        val response = overviewClient.get("$baseUrl/api/services") { header("Authorization", "Bearer $token") }
        if (!response.status.isSuccess()) throw ResponseException(response, "Service descriptions unavailable")
        return response.body()
    }

    suspend fun getOverviewTemperatureUnit(token: String): String? {
        val response = overviewClient.get("$baseUrl/api/config") { header("Authorization", "Bearer $token") }
        if (!response.status.isSuccess()) throw ResponseException(response, "Temperature units unavailable")
        val root = response.body<JsonObject>()
        val unit = ((root["unit_system"] as? JsonObject)?.get("temperature") as? JsonPrimitive)
        return unit?.takeIf { it.isString && it.content in setOf("°C", "°F") }?.content
    }

    suspend fun callOverviewRoutine(
        token: String,
        domain: String,
        entityId: String,
    ) {
        callOverviewService(token, ServiceCall(domain, "turn_on", buildJsonObject { put("entity_id", entityId) }))
    }

    suspend fun callOverviewService(
        token: String,
        call: ServiceCall,
    ) {
        val response =
            overviewClient.post("$baseUrl/api/services/${call.domain}/${call.service}") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(call.payload)
            }
        if (!response.status.isSuccess()) throw ResponseException(response, "Routine request rejected")
    }

    suspend fun callService(
        domain: String,
        service: String,
        payload: JsonObject,
    ) {
        retryOn401 {
            client.post("$baseUrl/api/services/$domain/$service") {
                header("Authorization", authHeader())
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
        }
    }

    /**
     * State history since [start] (ISO-8601) for [entityIds], one list per entity.
     *
     * [withAttributes] keeps attributes on every state (thermostats store their reading there);
     * otherwise the response is the minimal form: state and `last_changed` only.
     */
    suspend fun getHistory(
        entityIds: List<String>,
        start: String,
        withAttributes: Boolean,
    ): JsonArray =
        retryOn401 {
            client.get("$baseUrl/api/history/period/$start") {
                header("Authorization", authHeader())
                parameter("filter_entity_id", entityIds.joinToString(","))
                if (!withAttributes) {
                    parameter("minimal_response", "")
                    parameter("no_attributes", "")
                }
                parameter("significant_changes_only", if (withAttributes) "0" else "1")
            }
        }.body()

    /**
     * Fetches calendar events from a `calendar.*` entity within the given date-time window.
     *
     * @param entityId  The HA entity ID, e.g. `"calendar.personal"`.
     * @param start     ISO-8601 string for the window start, e.g. `"2026-05-30T00:00:00.000Z"`.
     * @param end       ISO-8601 string for the window end (exclusive).
     */
    suspend fun getCalendarEvents(
        entityId: String,
        start: String,
        end: String,
    ): List<HACalendarEvent> =
        retryOn401 {
            client.get("$baseUrl/api/calendars/$entityId") {
                header("Authorization", authHeader())
                parameter("start", start)
                parameter("end", end)
            }
        }.body()

    /**
     * Fetches all to-do items for the given `todo.*` entity via the HA REST service endpoint.
     *
     * Uses `POST /api/services/todo/get_items?return_response` which is supported on any HA
     * version that has the todo domain (2023.11+).
     *
     * Response body structure:
     * ```json
     * { "<entityId>": { "items": [ { "uid": "...", "summary": "...", ... } ] } }
     * ```
     *
     * @param entityId  HA entity ID, e.g. `"todo.shopping_list"`.
     */
    suspend fun fetchTodoItems(entityId: String): List<HATodoItem> =
        try {
            Logger.d(
                "HomeAssistantRestApi",
                "fetchTodoItems($entityId): POST $baseUrl/api/services/todo/get_items?return_response",
            )
            val response =
                retryOn401 {
                    client.post("$baseUrl/api/services/todo/get_items") {
                        header("Authorization", authHeader())
                        contentType(ContentType.Application.Json)
                        parameter("return_response", "true")
                        setBody(
                            buildJsonObject {
                                put("entity_id", entityId)
                            },
                        )
                    }
                }
            Logger.d("HomeAssistantRestApi", "fetchTodoItems($entityId): HTTP ${response.status.value}")
            val root = response.body<JsonObject>()
            Logger.d("HomeAssistantRestApi", "fetchTodoItems($entityId): response keys=${root.keys}")
            val serviceResponse = root["service_response"]?.jsonObject ?: root
            val entityObj = serviceResponse[entityId]?.jsonObject
            if (entityObj == null) {
                Logger.e("HomeAssistantRestApi", "To-do response missing entity key")
                throw Exception("To-do response missing entity key")
            }
            val itemsEl = entityObj["items"]
            if (itemsEl == null) {
                Logger.e("HomeAssistantRestApi", "To-do response missing items")
                throw Exception("To-do response missing items")
            }
            val decoded = HAJson.decodeFromJsonElement<List<HATodoItem>>(itemsEl)
            Logger.d("HomeAssistantRestApi", "fetchTodoItems($entityId): decoded ${decoded.size} items")
            decoded
        } catch (e: Exception) {
            Logger.e("HomeAssistantRestApi", "fetchTodoItems($entityId) failed: ${e.message}")
            throw e
        }

    fun close() {
        client.close()
    }

    /**
     * Creates a new calendar event via the HA `calendar.create_event` service.
     *
     * @param entityId   HA entity ID, e.g. `"calendar.home"`.
     * @param summary    Event title.
     * @param description  Optional event description.
     * @param dtstart    Local datetime string `"YYYY-MM-DD HH:MM:SS"`.
     * @param dtend      Local datetime string for the end time.
     */
    suspend fun createCalendarEvent(
        entityId: String,
        summary: String,
        description: String,
        dtstart: String,
        dtend: String,
    ) {
        retryOn401 {
            client.post("$baseUrl/api/services/calendar/create_event") {
                header("Authorization", authHeader())
                contentType(ContentType.Application.Json)
                setBody(
                    buildJsonObject {
                        put("entity_id", entityId)
                        put("summary", summary)
                        if (description.isNotBlank()) put("description", description)
                        put("start_date_time", dtstart)
                        put("end_date_time", dtend)
                    },
                )
            }
        }
    }

    /**
     * Creates a new to-do item on the given `todo.*` entity via the `todo/add_item` service.
     *
     * @param entityId      HA entity ID, e.g. `"todo.shopping_list"`.
     * @param item          The task summary / title.
     * @param description   Optional description.
     * @param dueDate       Optional ISO-8601 date string, e.g. `"2026-05-30"`.
     * @param dueDatetime   Optional ISO-8601 local datetime string, e.g. `"2026-05-30T14:00:00"`.
     *                      Takes precedence over [dueDate] when both are provided.
     */
    suspend fun createTodoItem(
        entityId: String,
        item: String,
        description: String,
        dueDate: String?,
        dueDatetime: String? = null,
    ) {
        val hasExtras = description.isNotBlank() || !dueDate.isNullOrBlank() || !dueDatetime.isNullOrBlank()
        // Some basic HA todo integrations (e.g. todo.shopping_list) reject any fields beyond
        // "item" and return HTTP 500. Try with extras first; on 500 fall back to item-only.
        if (hasExtras) {
            val first =
                retryOn401Lenient {
                    client.post("$baseUrl/api/services/todo/add_item") {
                        header("Authorization", authHeader())
                        contentType(ContentType.Application.Json)
                        setBody(
                            buildJsonObject {
                                put("entity_id", entityId)
                                put("item", item)
                                if (description.isNotBlank()) put("description", description)
                                if (!dueDatetime.isNullOrBlank()) {
                                    put("due_datetime", dueDatetime)
                                } else if (!dueDate.isNullOrBlank()) {
                                    put("due_date", dueDate)
                                }
                            },
                        )
                    }
                }
            if (first.status.isSuccess()) return
            if (first.status != HttpStatusCode.InternalServerError) {
                throw ResponseException(first, "HTTP ${first.status.value}")
            }
            // Fell through — retry with item-only (throws on non-2xx)
        }
        retryOn401 {
            client.post("$baseUrl/api/services/todo/add_item") {
                header("Authorization", authHeader())
                contentType(ContentType.Application.Json)
                setBody(
                    buildJsonObject {
                        put("entity_id", entityId)
                        put("item", item)
                    },
                )
            }
        }
    }

    // ── Retry helper ───────────────────────────────────────────────────────

    /**
     * Marks a to-do item as completed on the given `todo.*` entity.
     *
     * Uses `todo/update_item` with `status = "completed"`. The [itemUid] must be the HA
     * uid (or the item summary for integrations that don't use uids). Throws [ResponseException]
     * on non-2xx after optional token refresh.
     *
     * @param entityId  HA entity ID, e.g. `"todo.shopping_list"`.
     * @param itemUid   The todo item uid (or summary if uid is unavailable).
     */
    suspend fun completeTodoItem(
        entityId: String,
        itemUid: String,
    ) {
        retryOn401 {
            client.post("$baseUrl/api/services/todo/update_item") {
                header("Authorization", authHeader())
                contentType(ContentType.Application.Json)
                setBody(
                    buildJsonObject {
                        put("entity_id", entityId)
                        put("item", itemUid)
                        put("status", "completed")
                    },
                )
            }
        }
    }

    // ── Retry helper ───────────────────────────────────────────────────────

    /**
     * Like [retryOn401] but does NOT throw on non-2xx responses other than 401.
     * Returns the raw [HttpResponse] so the caller can inspect the status code.
     * Used for requests where we want to handle specific error codes (e.g. 500) ourselves.
     */
    private suspend fun retryOn401Lenient(block: suspend () -> HttpResponse): HttpResponse {
        val first = block()
        if (first.status == HttpStatusCode.Unauthorized) {
            val failed =
                first.call.request.headers["Authorization"]
                    ?.removePrefix("Bearer ")
            val refreshed = onUnauthorizedToken?.invoke(failed) ?: onUnauthorized?.invoke() ?: false
            if (refreshed) return block()
            throw ResponseException(first, "Unauthorized — token refresh unavailable or failed.")
        }
        return first
    }

    /**
     * Executes [block] and retries it once on HTTP 401 after calling [onUnauthorized].
     *
     * - If the first response is successful, returns it immediately.
     * - On 401: calls [onUnauthorized]. If it returns `true` (fresh token obtained), retries.
     * - If the retry also fails (any non-2xx), throws [ResponseException] so callers can
     *   distinguish 404 from 500 etc., matching Ktor's standard error-handling contract.
     * - If [onUnauthorized] is null or returns `false`, throws [ResponseException] immediately.
     */
    private suspend fun retryOn401(block: suspend () -> HttpResponse): HttpResponse {
        val first = block()
        if (first.status == HttpStatusCode.Unauthorized) {
            val failed =
                first.call.request.headers["Authorization"]
                    ?.removePrefix("Bearer ")
            val refreshed = onUnauthorizedToken?.invoke(failed) ?: onUnauthorized?.invoke() ?: false
            if (refreshed) {
                val retry = block()
                if (!retry.status.isSuccess()) {
                    throw ResponseException(retry, "Request failed after token refresh: HTTP ${retry.status.value}")
                }
                return retry
            }
            throw ResponseException(first, "Unauthorized — token refresh unavailable or failed.")
        }
        if (!first.status.isSuccess()) {
            throw ResponseException(first, "HTTP ${first.status.value}")
        }
        return first
    }
}

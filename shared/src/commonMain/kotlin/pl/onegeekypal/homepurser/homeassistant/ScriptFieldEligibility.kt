package pl.onegeekypal.homepurser.homeassistant

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityRegistryEntry

/** Declared UI fields cannot prove that a script consumes no undeclared variables. */
internal enum class ScriptFieldEligibility {
    Eligible,
    RequiresInputs,
    Unknown,
}

/** Evaluates one script against a current, unmodified response from HA's services endpoint. */
internal fun scriptFieldEligibility(
    entityId: String,
    registry: List<EntityRegistryEntry>,
    servicesResponse: JsonArray,
): ScriptFieldEligibility {
    if (!entityId.startsWith("script.")) return ScriptFieldEligibility.Unknown
    val entry =
        registry.filter { it.entityId == entityId }.singleOrNull()
            ?: return ScriptFieldEligibility.Unknown
    val key = entry.uniqueId
    if (entry.platform != "script" || !key.matches(Regex("[a-z0-9_]+")) ||
        key in setOf("turn_on", "turn_off", "toggle", "reload") ||
        registry.count { it.platform == "script" && it.uniqueId == key } != 1
    ) {
        return ScriptFieldEligibility.Unknown
    }

    val domains =
        servicesResponse.map { element ->
            val item = element as? JsonObject ?: return ScriptFieldEligibility.Unknown
            val domain = item["domain"] as? JsonPrimitive ?: return ScriptFieldEligibility.Unknown
            if (!domain.isString || domain.content.isBlank()) return ScriptFieldEligibility.Unknown
            item
        }
    val scriptDomain =
        domains
            .filter { (it["domain"] as JsonPrimitive).content == "script" }
            .singleOrNull() ?: return ScriptFieldEligibility.Unknown
    val services = scriptDomain["services"] as? JsonObject ?: return ScriptFieldEligibility.Unknown
    val service = services[key] as? JsonObject ?: return ScriptFieldEligibility.Unknown
    val fields = service["fields"] as? JsonObject ?: return ScriptFieldEligibility.Unknown
    var requiresInputs = false
    for (value in fields.values) {
        val field = value as? JsonObject ?: return ScriptFieldEligibility.Unknown
        val required = field["required"] ?: continue
        val primitive = required as? JsonPrimitive ?: return ScriptFieldEligibility.Unknown
        if (primitive.isString || primitive.content !in setOf("true", "false")) return ScriptFieldEligibility.Unknown
        if (primitive.content == "true") requiresInputs = true
    }
    return if (requiresInputs) ScriptFieldEligibility.RequiresInputs else ScriptFieldEligibility.Eligible
}

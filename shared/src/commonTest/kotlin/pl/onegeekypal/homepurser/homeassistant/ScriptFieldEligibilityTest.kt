package pl.onegeekypal.homepurser.homeassistant

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityRegistryEntry
import kotlin.test.Test
import kotlin.test.assertEquals

class ScriptFieldEligibilityTest {
    private val script = EntityRegistryEntry(entityId = "script.renamed", uniqueId = "original_id", platform = "script")

    private fun evaluate(
        fields: String,
        registry: List<EntityRegistryEntry> = listOf(script),
    ): ScriptFieldEligibility {
        val response =
            Json
                .parseToJsonElement(
                    """[{"domain":"script","services":{"original_id":{"fields":$fields}}}]""",
                ).jsonArray
        return scriptFieldEligibility("script.renamed", registry, response)
    }

    @Test
    fun declaredFieldsDetermineEligibility() {
        assertEquals(ScriptFieldEligibility.Eligible, evaluate("{}"))
        assertEquals(ScriptFieldEligibility.Eligible, evaluate("""{"message":{}}"""))
        assertEquals(
            ScriptFieldEligibility.RequiresInputs,
            evaluate("""{"message":{"required":true,"default":"hello"}}"""),
        )
        assertEquals(ScriptFieldEligibility.Eligible, evaluate("""{"message":{"required":false}}"""))
    }

    @Test
    fun malformedMetadataAndAmbiguousRegistryAreUnknown() {
        assertEquals(ScriptFieldEligibility.Unknown, evaluate("null"))
        assertEquals(ScriptFieldEligibility.Unknown, evaluate("""{"message":{"required":"false"}}"""))
        assertEquals(ScriptFieldEligibility.Unknown, evaluate("""{"message":{"required":null}}"""))
        assertEquals(
            ScriptFieldEligibility.Unknown,
            evaluate("{}", listOf(script, script.copy(entityId = "script.other"))),
        )
        assertEquals(ScriptFieldEligibility.Unknown, evaluate("{}", emptyList()))
        val malformed =
            Json
                .parseToJsonElement(
                    """[{"domain":"script","services":{"original_id":{"fields":{}}}},null]""",
                ).jsonArray
        assertEquals(
            ScriptFieldEligibility.Unknown,
            scriptFieldEligibility("script.renamed", listOf(script), malformed),
        )
    }
}

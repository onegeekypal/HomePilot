package pl.onegeekypal.homepilot.dashboard

import io.github.xxfast.kstore.Codec
import io.github.xxfast.kstore.KStore
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import pl.onegeekypal.homepilot.connection.ConnectionId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DashboardDocumentSchemaTest {
    private val tolerantCaller = Json { ignoreUnknownKeys = true }

    private class MemoryCodec(
        var bytes: String,
    ) : Codec<DashboardStoreDocument> {
        var writes = 0

        override suspend fun decode(): DashboardStoreDocument = Json.decodeFromString(bytes)

        override suspend fun encode(value: DashboardStoreDocument?) {
            writes++
            bytes = Json.encodeToString(value)
        }
    }

    @Test
    fun unsupportedStorageBlocksMutationAndPreservesOriginalBytes() =
        runTest {
            val originals =
                listOf(
                    """{"schemaVersion":19,"instances":{"doNotDelete":{}}}""",
                    """{"schemaVersion":999,"future":"doNotDelete"}""",
                    """{"schemaVersion":20,"legacyInstances":{}}""",
                    "{broken",
                )
            for (original in originals) {
                val codec = MemoryCodec(original)
                val repository = DashboardRepository(backgroundScope, KStore(codec = codec))
                assertFailsWith<IllegalStateException> { repository.awaitReady() }
                assertTrue(
                    repository.error.value
                        .orEmpty()
                        .contains("reset", ignoreCase = true),
                )
                assertFailsWith<IllegalStateException> { repository.createDashboard(ConnectionId("account"), "Home") }
                assertEquals(original, codec.bytes)
                assertEquals(0, codec.writes)
            }
        }

    @Test
    fun onlyExplicitCurrentSchemaIsAccepted() {
        val invalidVersions = (1..19).map(Int::toString) + listOf("0", "999", "null", "\"20\"", "20.5")
        for (version in invalidVersions) {
            assertFailsWith<SerializationException> {
                tolerantCaller.decodeFromString<DashboardStoreDocument>(
                    """{"schemaVersion":$version,"connections":{}}""",
                )
            }
        }
        assertFailsWith<SerializationException> { tolerantCaller.decodeFromString<DashboardStoreDocument>("{}") }
        assertFailsWith<SerializationException> { Json.encodeToString(DashboardStoreDocument(schemaVersion = 19)) }
    }

    @Test
    fun currentSchemaRejectsOldFieldsEvenWithTolerantCaller() {
        for (field in listOf("instances", "legacyInstances", "migratedFromVersion")) {
            assertFailsWith<SerializationException> {
                tolerantCaller.decodeFromString<DashboardStoreDocument>("""{"schemaVersion":20,"$field":{}}""")
            }
        }
        for (oldBlock in listOf(
            """{"id":"block","rank":0,"blockType":"BlockGroup"}""",
            """{"id":"block","rank":0,"blockType":"CollapsibleHeaderSection"}""",
            """{"id":"block","rank":0,"headerAction":null}""",
            """{"id":"block","rank":0,"items":[{"id":"card","rank":0,"entityId":"light.a","variant":"Toggle"}]}""",
            """{"id":"block","rank":0,"items":[{"id":"card","rank":0}]}""",
            """{"id":"block","rank":0,"dynamicDefinition":{"source":{"kind":"Rooms"},"layout":"Grid"}}""",
            """{"id":"block","rank":0,"dynamicDefinition":{"source":{"kind":"Rooms"},"showAll":true}}""",
        )) {
            assertFailsWith<Exception> {
                tolerantCaller.decodeFromString<DashboardStoreDocument>(
                    documentWithBlock(oldBlock),
                )
            }
        }
    }

    @Test
    fun currentSectionsAndCardsRoundTripWithoutAliases() {
        val item = DashboardItem("card", "light.a", CardVariant.Brightness, 0)
        val blocks =
            listOf(
                DashboardContainerDefinition(
                    "vertical",
                    rank = 0,
                    blockType = DashboardBlockType.VerticalSection,
                    responsiveLayout =
                        DashboardResponsiveLayout(
                            DashboardBreakpointLayout(DashboardLayoutFlow.HorizontalScroll, 2),
                        ),
                ),
                DashboardContainerDefinition(
                    "horizontal",
                    rank = 1024,
                    blockType = DashboardBlockType.HorizontalSection,
                ),
                DashboardContainerDefinition("grid", rank = 2048, items = listOf(item)),
            )
        val document =
            DashboardStoreDocument(
                connections =
                    mapOf(
                        "account" to
                            InstanceDashboards(
                                "home",
                                listOf(DashboardDefinition("home", "Home", rank = 0, containers = blocks)),
                            ),
                    ),
            )
        val encoded = Json.encodeToString(document)
        assertFalse("legacyInstances" in encoded)
        assertFalse("\"instances\"" in encoded)
        assertEquals(document, tolerantCaller.decodeFromString<DashboardStoreDocument>(encoded))
    }

    private fun documentWithBlock(block: String): String =
        """
        {"schemaVersion":20,"connections":{"account":{"activeDashboardId":"home","dashboards":[
          {"id":"home","name":"Home","rank":0,"containers":[$block]}
        ]}}}
        """.trimIndent()
}

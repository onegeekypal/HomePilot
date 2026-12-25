package pl.onegeekypal.homepurser.licences

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** One third-party component to credit in the app. Fields are described in docs/THIRD_PARTY_LICENSES.md. */
data class ThirdPartyNotice(
    val id: String,
    val name: String,
    val version: String,
    val licence: String,
    val copyright: String?,
    val url: String,
    /** Files in `third-party/texts/` to show in full, in order. */
    val texts: List<String>,
    val remark: String?,
    /** Name of the component that contains this code, when it was copied into another one. */
    val partOf: String?,
) {
    fun matches(query: String): Boolean {
        val term = query.trim()
        return name.contains(term, ignoreCase = true) || licence.contains(term, ignoreCase = true)
    }
}

/** Reads the bundled `third-party/notices.json`, the only list of what the apps ship. */
object ThirdPartyNotices {
    private val json = Json { ignoreUnknownKeys = true }

    /** The entries for [platform] (`android` or `ios`), in file order. */
    @Throws(SerializationException::class)
    fun forPlatform(
        notices: String,
        platform: String,
    ): List<ThirdPartyNotice> {
        val components = json.decodeFromString<NoticesFile>(notices).components
        val names = components.associate { it.id to it.name }
        return components.filter { platform in it.platforms }.map {
            ThirdPartyNotice(
                id = it.id,
                name = it.name,
                version = it.version,
                licence = it.licence,
                copyright = it.copyright,
                url = it.url,
                texts = it.texts,
                remark = it.remark,
                partOf = it.embeddedIn?.let(names::get),
            )
        }
    }
}

@Serializable
private class NoticesFile(
    val components: List<NoticeEntry>,
)

@Serializable
private class NoticeEntry(
    val id: String,
    val name: String,
    val version: String,
    val platforms: List<String>,
    val licence: String,
    val copyright: String?,
    val url: String,
    val texts: List<String>,
    val remark: String? = null,
    val embeddedIn: String? = null,
)

package pl.onegeekypal.homepurser.store

internal expect fun createSecretStore(): SecretStore

internal sealed interface SecretRead {
    data class Found(
        val value: String,
    ) : SecretRead {
        override fun toString(): String = "Found(<redacted>)"
    }

    data object Absent : SecretRead

    data object Unavailable : SecretRead
}

internal interface SecretBackend {
    fun read(key: String): SecretRead

    fun write(
        key: String,
        value: String,
    ): Boolean

    /** Missing is a successful no-op; inaccessible storage must return false. */
    fun delete(key: String): Boolean
}

internal class SecretStorageUnavailable : Exception("Protected credential storage is unavailable; unlock and retry")

class SecretStore internal constructor(
    private val backend: SecretBackend,
) {
    fun putString(
        key: String,
        value: String,
    ): Boolean = backend.write(key, value)

    fun getString(key: String): String? =
        when (val result = backend.read(key)) {
            is SecretRead.Found -> result.value
            SecretRead.Absent -> null
            SecretRead.Unavailable -> throw SecretStorageUnavailable()
        }

    fun contains(key: String): Boolean = getString(key) != null

    fun remove(key: String): Boolean = backend.delete(key)
}

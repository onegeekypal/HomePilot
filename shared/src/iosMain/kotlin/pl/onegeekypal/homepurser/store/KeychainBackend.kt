@file:OptIn(kotlinx.cinterop.BetaInteropApi::class)

package pl.onegeekypal.homepurser.store

import kotlinx.cinterop.*
import platform.CoreFoundation.*
import platform.Foundation.*
import platform.Security.*

internal const val CONNECTION_KEYCHAIN_SERVICE = "pl.onegeekypal.homepurser.connections"
private const val INSTALL_MARKER = "pl.onegeekypal.homepurser.connectionKeychain.v1"

/** Injectable native boundary: only errSecItemNotFound represents absence. */
internal interface KeychainDriver {
    fun read(key: String): Pair<Int, String?>

    fun write(
        key: String,
        value: String,
    ): Int

    fun delete(key: String): Int

    fun clearService(): Int
}

internal class IosKeychainBackend(
    private val driver: KeychainDriver,
    private val installed: () -> Boolean,
    private val markInstalled: () -> Unit,
) : SecretBackend {
    private fun prepare(): Boolean {
        if (installed()) return true
        val status = driver.clearService()
        if (status != errSecSuccess && status != errSecItemNotFound) return false
        markInstalled()
        return true
    }

    override fun read(key: String): SecretRead {
        if (!prepare()) return SecretRead.Unavailable
        val (status, value) = driver.read(key)
        return when (status) {
            errSecSuccess -> value?.let { SecretRead.Found(it) } ?: SecretRead.Unavailable
            errSecItemNotFound -> SecretRead.Absent
            else -> SecretRead.Unavailable
        }
    }

    override fun write(
        key: String,
        value: String,
    ): Boolean = prepare() && driver.write(key, value) == errSecSuccess

    override fun delete(key: String): Boolean {
        if (!prepare()) return false
        val status = driver.delete(key)
        return status == errSecSuccess || status == errSecItemNotFound
    }
}

private class NativeKeychainDriver : KeychainDriver {
    private fun <T> query(
        key: String? = null,
        extra: Map<CFStringRef?, CFTypeRef?> = emptyMap(),
        action: (CFDictionaryRef?) -> T,
    ): T {
        val service = CFBridgingRetain(CONNECTION_KEYCHAIN_SERVICE)
        val account = key?.let { CFBridgingRetain(it) }
        val pairs =
            mutableMapOf<CFStringRef?, CFTypeRef?>(
                kSecClass to kSecClassGenericPassword,
                kSecAttrService to service,
                kSecAttrSynchronizable to kCFBooleanFalse,
            )
        if (account != null) pairs[kSecAttrAccount] = account
        pairs.putAll(extra)
        val dictionary = CFDictionaryCreateMutable(null, pairs.size.convert(), null, null)
        return try {
            pairs.forEach { (k, v) -> CFDictionaryAddValue(dictionary, k, v) }
            action(dictionary)
        } finally {
            if (dictionary != null) CFRelease(dictionary)
            if (account != null) CFBridgingRelease(account)
            CFBridgingRelease(service)
        }
    }

    override fun read(key: String): Pair<Int, String?> =
        query(
            key,
            mapOf(
                kSecReturnData to kCFBooleanTrue,
                kSecMatchLimit to kSecMatchLimitOne,
            ),
        ) { query ->
            memScoped {
                val result = alloc<CFTypeRefVar>()
                result.value = null
                val status = SecItemCopyMatching(query, result.ptr)
                val data = result.value?.let { CFBridgingRelease(it) } as? NSData
                val value = data?.let { NSString.create(it, NSUTF8StringEncoding)?.toString() }
                status to value
            }
        }

    override fun write(
        key: String,
        value: String,
    ): Int {
        val data = NSString.create(string = value).dataUsingEncoding(NSUTF8StringEncoding) ?: return errSecParam
        val retained = CFBridgingRetain(data)
        return try {
            val added =
                query(
                    key,
                    mapOf(
                        kSecValueData to retained,
                        kSecAttrAccessible to kSecAttrAccessibleWhenUnlockedThisDeviceOnly,
                    ),
                ) { SecItemAdd(it, null) }
            if (added != errSecDuplicateItem) return added
            val attributes = CFDictionaryCreateMutable(null, 1, null, null)
            try {
                CFDictionaryAddValue(attributes, kSecValueData, retained)
                query(key) { SecItemUpdate(it, attributes) }
            } finally {
                if (attributes != null) CFRelease(attributes)
            }
        } finally {
            CFBridgingRelease(retained)
        }
    }

    override fun delete(key: String): Int = query(key) { SecItemDelete(it) }

    override fun clearService(): Int = query { SecItemDelete(it) }
}

internal actual fun createSecretStore(): SecretStore {
    val defaults = NSUserDefaults.standardUserDefaults
    return SecretStore(
        IosKeychainBackend(
            NativeKeychainDriver(),
            installed = { defaults.boolForKey(INSTALL_MARKER) },
            markInstalled = { defaults.setBool(true, forKey = INSTALL_MARKER) },
        ),
    )
}

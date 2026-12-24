@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package pl.onegeekypal.homepurser.auth

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import platform.CoreCrypto.CC_SHA256
import platform.Security.SecRandomCopyBytes
import platform.Security.errSecSuccess
import platform.Security.kSecRandomDefault

internal actual object SecureOAuthCrypto {
    actual fun randomBytes(size: Int): ByteArray {
        require(size > 0)
        val bytes = ByteArray(size)
        val status = bytes.usePinned { SecRandomCopyBytes(kSecRandomDefault, size.toULong(), it.addressOf(0)) }
        check(status == errSecSuccess) { "Secure random generation failed" }
        return bytes
    }

    actual fun sha256(bytes: ByteArray): ByteArray {
        require(bytes.isNotEmpty())
        val digest = ByteArray(32)
        bytes.usePinned { input ->
            digest.usePinned { output ->
                checkNotNull(CC_SHA256(input.addressOf(0), bytes.size.toUInt(), output.addressOf(0).reinterpret()))
            }
        }
        return digest
    }
}

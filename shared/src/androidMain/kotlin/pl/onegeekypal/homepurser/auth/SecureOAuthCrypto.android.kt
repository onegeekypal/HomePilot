package pl.onegeekypal.homepurser.auth

import java.security.MessageDigest
import java.security.SecureRandom

internal actual object SecureOAuthCrypto {
    private val random = SecureRandom()

    actual fun randomBytes(size: Int): ByteArray = ByteArray(size).also(random::nextBytes)

    actual fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)
}

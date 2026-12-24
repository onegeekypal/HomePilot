package pl.onegeekypal.homepurser.auth

/** Platform cryptography; failure must abort authorization rather than fall back to Random. */
internal expect object SecureOAuthCrypto {
    fun randomBytes(size: Int): ByteArray

    fun sha256(bytes: ByteArray): ByteArray
}

internal fun base64Url(bytes: ByteArray): String {
    val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    val result = StringBuilder((bytes.size * 4 + 2) / 3)
    var offset = 0
    while (offset < bytes.size) {
        val a = bytes[offset++].toInt() and 255
        val b = if (offset < bytes.size) bytes[offset++].toInt() and 255 else -1
        val c = if (offset < bytes.size) bytes[offset++].toInt() and 255 else -1
        result.append(alphabet[a shr 2])
        result.append(alphabet[((a and 3) shl 4) or (if (b >= 0) b shr 4 else 0)])
        if (b >= 0) result.append(alphabet[((b and 15) shl 2) or (if (c >= 0) c shr 6 else 0)])
        if (c >= 0) result.append(alphabet[c and 63])
    }
    return result.toString()
}

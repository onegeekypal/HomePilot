package pl.onegeekypal.homepurser.auth

import kotlin.test.Test
import kotlin.test.assertEquals

class SecureOAuthCryptoTest {
    @Test
    fun s256MatchesRfc7636Vector() {
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        assertEquals(
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
            base64Url(SecureOAuthCrypto.sha256(verifier.encodeToByteArray())),
        )
    }
}

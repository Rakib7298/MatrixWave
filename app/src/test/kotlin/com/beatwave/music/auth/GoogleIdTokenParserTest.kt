package com.beatwave.music.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class GoogleIdTokenParserTest {

    private fun buildJwt(payloadJson: String): String {
        val header = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"alg":"RS256","typ":"JWT"}""".toByteArray(Charsets.UTF_8))
        val body = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(payloadJson.toByteArray(Charsets.UTF_8))
        return "$header.$body.signature_placeholder"
    }

    @Test
    fun parsesValidGoogleIdTokenClaims() {
        val jwt = buildJwt(
            """
            {
              "iss": "https://accounts.google.com",
              "aud": "12345.apps.googleusercontent.com",
              "sub": "109876543210",
              "email": "user@example.com",
              "email_verified": true,
              "name": "Matrix Listener",
              "picture": "https://lh3.googleusercontent.com/avatar.png",
              "exp": 2000000000
            }
            """.trimIndent(),
        )

        val result = GoogleIdTokenParser.parseAndValidateClaims(
            idToken = jwt,
            expectedAudience = "12345.apps.googleusercontent.com",
            nowEpochSec = 1700000000L,
        )

        assertTrue(result.isSuccess)
        val profile = result.getOrThrow()
        assertEquals("109876543210", profile.subjectId)
        assertEquals("Matrix Listener", profile.displayName)
        assertEquals("user@example.com", profile.email)
        assertTrue(profile.emailVerified)
        assertEquals("https://lh3.googleusercontent.com/avatar.png", profile.avatarUrl)
    }

    @Test
    fun rejectsExpiredOrMismatchedAudienceOrWrongIssuerTokens() {
        val expiredJwt = buildJwt(
            """{"iss":"https://accounts.google.com","aud":"clientA","sub":"1","exp":1600000000}""",
        )
        assertTrue(
            GoogleIdTokenParser.parseAndValidateClaims(expiredJwt, "clientA", nowEpochSec = 1700000000L).isFailure,
        )

        val wrongAudJwt = buildJwt(
            """{"iss":"https://accounts.google.com","aud":"clientB","sub":"1","exp":2000000000}""",
        )
        assertTrue(
            GoogleIdTokenParser.parseAndValidateClaims(wrongAudJwt, "clientA", nowEpochSec = 1700000000L).isFailure,
        )

        val wrongIssJwt = buildJwt(
            """{"iss":"https://evil.example.com","aud":"clientA","sub":"1","exp":2000000000}""",
        )
        assertTrue(
            GoogleIdTokenParser.parseAndValidateClaims(wrongIssJwt, "clientA", nowEpochSec = 1700000000L).isFailure,
        )

        assertTrue(
            GoogleIdTokenParser.parseAndValidateClaims("not.a.valid.jwt.token", "clientA").isFailure,
        )
    }
}

package com.everybuy.mobile.updater

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubReleaseClientTest {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    private fun buildResponse(
        code: Int,
        body: String = "",
        headers: Map<String, String> = emptyMap(),
    ): Response {
        val builder = Response.Builder()
            .request(Request.Builder().url(UpdateVersionLogic.RELEASES_API_URL).build())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("Test")
            .body(body.toResponseBody("application/json".toMediaType()))
        headers.forEach { (name, value) -> builder.header(name, value) }
        return builder.build()
    }

    @Test
    fun mapsNotModifiedResponse() {
        val outcome = GitHubReleaseClient.mapFetchResponse(buildResponse(304), json)
        assertTrue(outcome is FetchReleasesOutcome.NotModified)
    }

    @Test
    fun mapsRateLimitResponses() {
        val forbiddenRateLimited = GitHubReleaseClient.mapFetchResponse(
            buildResponse(403, headers = mapOf("X-RateLimit-Remaining" to "0")),
            json,
        ) as FetchReleasesOutcome.Failure
        assertTrue(forbiddenRateLimited.isRateLimited)
        assertTrue(forbiddenRateLimited.message.contains("rate limit", ignoreCase = true))

        val tooManyRequests = GitHubReleaseClient.mapFetchResponse(
            buildResponse(429),
            json,
        ) as FetchReleasesOutcome.Failure
        assertTrue(tooManyRequests.isRateLimited)
    }

    @Test
    fun mapsGenericHttpErrorAndMalformedJson() {
        val serverError = GitHubReleaseClient.mapFetchResponse(
            buildResponse(503),
            json,
        ) as FetchReleasesOutcome.Failure
        assertFalse(serverError.isRateLimited)
        assertTrue(serverError.message.contains("503"))

        val invalidJson = GitHubReleaseClient.mapFetchResponse(
            buildResponse(200, body = "{not-valid"),
            json,
        )
        assertTrue(invalidJson is FetchReleasesOutcome.Failure)
    }

    @Test
    fun parsesReleasesAndCapturesEtag() {
        val payload = """
            [
              {
                "tag_name": "v1.4.0-dev.1",
                "draft": false,
                "prerelease": true,
                "body": "- Added updater",
                "assets": [
                  {
                    "name": "everybuy-v1.4.0-dev.1-universal.apk",
                    "size": 123456,
                    "browser_download_url": "https://github.com/loixrang/everybuy-mobile/releases/download/v1.4.0-dev.1/everybuy-v1.4.0-dev.1-universal.apk",
                    "digest": "sha256:0000000000000000000000000000000000000000000000000000000000000000"
                  }
                ]
              }
            ]
        """.trimIndent()
        val outcome = GitHubReleaseClient.mapFetchResponse(
            buildResponse(200, body = payload, headers = mapOf("ETag" to "\"abc123\"")),
            json,
        ) as FetchReleasesOutcome.Success
        assertEquals("\"abc123\"", outcome.etag)
        assertEquals(1, outcome.releases.size)
        assertEquals("v1.4.0-dev.1", outcome.releases.first().tagName)
        assertEquals("everybuy-v1.4.0-dev.1-universal.apk", outcome.releases.first().assets.first().name)
    }
}

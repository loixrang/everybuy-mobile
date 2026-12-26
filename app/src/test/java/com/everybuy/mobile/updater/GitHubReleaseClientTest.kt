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
    fun requestUsesExactRepositoryEndpointAndRequiredHeaders() {
        val request = GitHubReleaseClient.buildReleasesRequest()
        assertEquals("https://api.github.com/repos/loixrang/everybuy-mobile/releases", request.url.toString())
        assertEquals("application/vnd.github+json", request.header("Accept"))
        assertTrue(request.header("User-Agent").orEmpty().startsWith("Everybuy-Android/"))
        assertFalse(request.header("User-Agent").isNullOrBlank())
    }

    @Test
    fun conditionalRequestCarriesEtag() {
        val request = GitHubReleaseClient.buildReleasesRequest("\"release-etag\"")
        assertEquals("\"release-etag\"", request.header("If-None-Match"))
    }

    @Test
    fun mapsNotModifiedResponse() {
        val outcome = GitHubReleaseClient.mapFetchResponse(buildResponse(304), json, logDebug = false)
        assertTrue(outcome is FetchReleasesOutcome.NotModified)
    }

    @Test
    fun mapsRateLimitResponses() {
        val forbiddenRateLimited = GitHubReleaseClient.mapFetchResponse(
            buildResponse(403, headers = mapOf("X-RateLimit-Remaining" to "0")),
            json,
            logDebug = false,
        ) as FetchReleasesOutcome.Failure
        assertTrue(forbiddenRateLimited.isRateLimited)
        assertEquals("Too many update checks. Try again later.", forbiddenRateLimited.message)

        val tooManyRequests = GitHubReleaseClient.mapFetchResponse(
            buildResponse(429),
            json,
            logDebug = false,
        ) as FetchReleasesOutcome.Failure
        assertTrue(tooManyRequests.isRateLimited)

        val bodySignalsRateLimit = GitHubReleaseClient.classifyHttpError(
            code = 403,
            rateLimitRemaining = "12",
            responseBody = """{"message":"API rate limit exceeded for this address."}""",
        )
        assertTrue(bodySignalsRateLimit.isRateLimited)
    }

    @Test
    fun distinguishesNonRateLimitForbiddenAndNotFound() {
        val forbidden = GitHubReleaseClient.classifyHttpError(
            code = 403,
            rateLimitRemaining = "49",
            responseBody = """{"message":"Resource not accessible by integration"}""",
        )
        assertFalse(forbidden.isRateLimited)
        assertEquals("Updates aren’t available right now. Try again later.", forbidden.message)

        val notFound = GitHubReleaseClient.classifyHttpError(
            code = 404,
            rateLimitRemaining = "49",
            responseBody = """{"message":"Not Found"}""",
        )
        assertFalse(notFound.isRateLimited)
        assertEquals("Couldn’t find Everybuy updates. Try again later.", notFound.message)
    }

    @Test
    fun rateLimitMessageUsesRetryAfterOrResetTime() {
        val now = 1_800_000_000_000L
        val retryAfter = GitHubReleaseClient.classifyHttpError(
            code = 429,
            rateLimitRemaining = "10",
            retryAfter = "120",
            nowMillis = now,
        )
        assertTrue(retryAfter.message.contains("2 minutes"))

        val reset = GitHubReleaseClient.classifyHttpError(
            code = 403,
            rateLimitRemaining = "0",
            rateLimitReset = ((now / 1000L) + 3600L).toString(),
            nowMillis = now,
        )
        assertTrue(reset.message.contains("1 hour"))
        assertEquals(3600L, GitHubReleaseClient.retryDelaySeconds(null, ((now / 1000L) + 3600L).toString(), now))
    }

    @Test
    fun mapsGenericHttpErrorAndMalformedJson() {
        val serverError = GitHubReleaseClient.mapFetchResponse(
            buildResponse(503),
            json,
            logDebug = false,
        ) as FetchReleasesOutcome.Failure
        assertFalse(serverError.isRateLimited)
        assertEquals("Updates are temporarily unavailable. Try again later.", serverError.message)

        val invalidJson = GitHubReleaseClient.mapFetchResponse(
            buildResponse(200, body = "{not-valid"),
            json,
            logDebug = false,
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
            logDebug = false,
        ) as FetchReleasesOutcome.Success
        assertEquals("\"abc123\"", outcome.etag)
        assertEquals(1, outcome.releases.size)
        assertEquals("v1.4.0-dev.1", outcome.releases.first().tagName)
        assertEquals("everybuy-v1.4.0-dev.1-universal.apk", outcome.releases.first().assets.first().name)
    }
}

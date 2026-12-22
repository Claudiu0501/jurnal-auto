package dk.jurnalauto.regnskab

import dk.jurnalauto.domain.RegnskabHttpResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RegnskabClientTest {
    @Test
    fun testConnectionCallsStatusEndpointAndParsesSuccess() {
        val transport = FakeTransport(
            getResult = RegnskabHttpResult(
                200,
                """{"ok":true,"companyName":"Andreea Rengøring","year":2026,"month":12,"currentMonthKm":31.2,"currentMonthTrips":5,"totalYearKm":200.0,"totalYearTrips":20,"kmRate":3.94,"lastSyncAt":""}""",
            ),
        )
        val status = RegnskabClient(transport).testConnection(
            " https://regnskab.andreearengoering.com/ ",
            " secret-token ",
        ).getOrThrow()
        assertEquals("https://regnskab.andreearengoering.com/api/korsel/sync/status", transport.lastGetUrl)
        assertEquals("secret-token", transport.lastToken)
        assertEquals("Andreea Rengøring", status.companyName)
        assertEquals(31.2, status.currentMonthKm, 0.0001)
    }

    @Test
    fun testConnectionFailsOnUnauthorizedToken() {
        val transport = FakeTransport(getResult = RegnskabHttpResult(401, """{"ok":false}"""))
        val result = RegnskabClient(transport).testConnection("https://regnskab.andreearengoering.com", "bad")
        assertTrue(result.isFailure)
        assertEquals("Token invalid", result.exceptionOrNull()?.message)
    }

    @Test
    fun syncPostsJsonBodyAndParsesIdempotentResponse() {
        val transport = FakeTransport(
            postResult = RegnskabHttpResult(
                200,
                """{"ok":true,"inserted":1,"updated":2,"deleted":1,"skipped":0,"lastSyncAt":"2026-12-22T10:00:00Z","monthlySummary":{"currentMonthKm":14.8,"currentMonthTrips":1}}""",
            ),
        )
        val body = """{"trips":[],"deletedExternalIds":["jurnal-auto-9"]}"""
        val response = RegnskabClient(transport).sync(
            "https://regnskab.andreearengoering.com",
            "secret-token",
            body,
        ).getOrThrow()
        assertEquals("https://regnskab.andreearengoering.com/api/korsel/sync", transport.lastPostUrl)
        assertEquals("secret-token", transport.lastToken)
        assertEquals(body, transport.lastBody)
        assertEquals(1, response.inserted)
        assertEquals(2, response.updated)
        assertEquals(1, response.deleted)
        assertEquals(14.8, response.currentMonthKm, 0.0001)
    }

    @Test
    fun syncFailsWhenServerReturnsHttpError() {
        val transport = FakeTransport(postResult = RegnskabHttpResult(500, "oops"))
        val result = RegnskabClient(transport).sync("https://regnskab.andreearengoering.com", "token", "{}")
        assertTrue(result.isFailure)
        assertEquals("HTTP 500", result.exceptionOrNull()?.message)
    }

    @Test
    fun missingTokenIsRejectedBeforeNetworkCall() {
        val transport = FakeTransport()
        val result = RegnskabClient(transport).testConnection("https://regnskab.andreearengoering.com", "  ")
        assertTrue(result.isFailure)
        assertEquals(null, transport.lastGetUrl)
    }

    private class FakeTransport(
        private val getResult: RegnskabHttpResult = RegnskabHttpResult(200, """{"ok":true}"""),
        private val postResult: RegnskabHttpResult = RegnskabHttpResult(200, """{"ok":true}"""),
    ) : RegnskabTransport {
        var lastGetUrl: String? = null
        var lastPostUrl: String? = null
        var lastToken: String? = null
        var lastBody: String? = null

        override fun get(url: String, token: String): RegnskabHttpResult {
            lastGetUrl = url
            lastToken = token
            return getResult
        }

        override fun post(url: String, token: String, body: String): RegnskabHttpResult {
            lastPostUrl = url
            lastToken = token
            lastBody = body
            return postResult
        }
    }
}

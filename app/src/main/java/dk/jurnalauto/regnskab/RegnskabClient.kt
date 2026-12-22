package dk.jurnalauto.regnskab

import dk.jurnalauto.domain.RegnskabHttpResult
import dk.jurnalauto.domain.RegnskabResponseParser
import dk.jurnalauto.domain.RegnskabStatus
import dk.jurnalauto.domain.RegnskabSyncResponse
import dk.jurnalauto.domain.normalizeRegnskabUrl
import java.net.HttpURLConnection
import java.net.URL

interface RegnskabTransport {
    fun get(url: String, token: String): RegnskabHttpResult
    fun post(url: String, token: String, body: String): RegnskabHttpResult
}

class UrlRegnskabTransport : RegnskabTransport {
    override fun get(url: String, token: String): RegnskabHttpResult = request("GET", url, token, null)

    override fun post(url: String, token: String, body: String): RegnskabHttpResult = request("POST", url, token, body)

    private fun request(method: String, url: String, token: String, body: String?): RegnskabHttpResult {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12_000
            readTimeout = 20_000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("X-Korsel-Token", token)
            setRequestProperty("Accept", "application/json")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        return try {
            if (body != null) {
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            RegnskabHttpResult(code, text)
        } finally {
            connection.disconnect()
        }
    }
}

class RegnskabClient(
    private val transport: RegnskabTransport = UrlRegnskabTransport(),
) {
    fun testConnection(serverUrl: String, token: String): Result<RegnskabStatus> {
        val base = normalizeRegnskabUrl(serverUrl)
        if (base.isBlank() || token.isBlank()) {
            return Result.failure(IllegalStateException("Completează URL-ul și cheia de sync"))
        }
        return runCatching {
            val result = transport.get("$base/api/korsel/sync/status", token.trim())
            RegnskabResponseParser.parseStatus(result.code, result.body).getOrThrow()
        }
    }

    fun sync(serverUrl: String, token: String, body: String): Result<RegnskabSyncResponse> {
        val base = normalizeRegnskabUrl(serverUrl)
        if (base.isBlank() || token.isBlank()) {
            return Result.failure(IllegalStateException("Completează URL-ul și cheia de sync"))
        }
        return runCatching {
            val result = transport.post("$base/api/korsel/sync", token.trim(), body)
            RegnskabResponseParser.parseSync(result.code, result.body).getOrThrow()
        }
    }
}

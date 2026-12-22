package dk.jurnalauto.update

import dk.jurnalauto.domain.GitHubReleaseInfo
import dk.jurnalauto.domain.GitHubReleaseParser
import dk.jurnalauto.domain.SemanticVersion
import java.net.HttpURLConnection
import java.net.URL

data class AvailableUpdate(
    val tagName: String,
    val versionLabel: String,
    val downloadUrl: String,
)

sealed class UpdateCheckResult {
    data class UpToDate(val currentLabel: String) : UpdateCheckResult()
    data class Available(val update: AvailableUpdate) : UpdateCheckResult()
    data object Failed : UpdateCheckResult()
}

interface UpdateTransport {
    fun getLatestRelease(): Pair<Int, String>
}

class UrlUpdateTransport : UpdateTransport {
    override fun getLatestRelease(): Pair<Int, String> {
        val connection = (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 6_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "JurnalAuto-Android")
        }
        return try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            code to body
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val LATEST_RELEASE_URL = "https://api.github.com/repos/Claudiu0501/jurnal-auto/releases/latest"
    }
}

class UpdateChecker(
    private val transport: UpdateTransport = UrlUpdateTransport(),
) {
    fun check(currentVersionName: String): UpdateCheckResult {
        val (code, body) = runCatching { transport.getLatestRelease() }.getOrElse {
            return UpdateCheckResult.Failed
        }
        if (code !in 200..299) return UpdateCheckResult.Failed
        val release = GitHubReleaseParser.parse(body) ?: return UpdateCheckResult.Failed
        val currentLabel = "v${SemanticVersion.parse(currentVersionName)?.label() ?: currentVersionName.removePrefix("v")}"
        return if (SemanticVersion.isNewer(release.tagName, currentVersionName)) {
            UpdateCheckResult.Available(
                AvailableUpdate(
                    tagName = release.tagName,
                    versionLabel = release.versionLabel,
                    downloadUrl = release.downloadUrl,
                ),
            )
        } else {
            UpdateCheckResult.UpToDate(currentLabel)
        }
    }

    fun parseRelease(body: String): GitHubReleaseInfo? = GitHubReleaseParser.parse(body)
}

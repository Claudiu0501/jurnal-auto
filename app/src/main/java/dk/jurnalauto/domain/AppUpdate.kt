package dk.jurnalauto.domain

data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<SemanticVersion> {
    override fun compareTo(other: SemanticVersion): Int {
        return compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch })
    }

    fun label(): String = "$major.$minor.$patch"

    companion object {
        fun parse(raw: String?): SemanticVersion? {
            val cleaned = raw?.trim()?.removePrefix("v")?.removePrefix("V").orEmpty()
            if (cleaned.isBlank()) return null
            val parts = cleaned.split('.', '-', '+')
            val major = parts.getOrNull(0)?.toIntOrNull() ?: return null
            val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
            val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
            return SemanticVersion(major, minor, patch)
        }

        fun isNewer(remote: String?, current: String?): Boolean {
            val remoteVersion = parse(remote) ?: return false
            val currentVersion = parse(current) ?: return false
            return remoteVersion > currentVersion
        }
    }
}

data class GitHubReleaseInfo(
    val tagName: String,
    val versionLabel: String,
    val htmlUrl: String,
    val downloadUrl: String,
)

object GitHubReleaseParser {
    fun parse(body: String): GitHubReleaseInfo? {
        val root = runCatching { SimpleJson.asObject(SimpleJson.parse(body)) }.getOrNull() ?: return null
        val tagName = SimpleJson.asString(root["tag_name"]).ifBlank {
            SimpleJson.asString(root["name"])
        }
        val version = SemanticVersion.parse(tagName) ?: return null
        val htmlUrl = SimpleJson.asString(root["html_url"])
        val assets = SimpleJson.asArray(root["assets"]).map { SimpleJson.asObject(it) }
        val apkUrl = assets.firstOrNull { asset ->
            SimpleJson.asString(asset["name"]).endsWith(".apk", ignoreCase = true)
        }?.let { SimpleJson.asString(it["browser_download_url"]) }.orEmpty()
        val downloadUrl = apkUrl.ifBlank { htmlUrl }
        if (downloadUrl.isBlank()) return null
        return GitHubReleaseInfo(
            tagName = tagName,
            versionLabel = "v${version.label()}",
            htmlUrl = htmlUrl,
            downloadUrl = downloadUrl,
        )
    }
}

object UpdateCheckThrottle {
    const val INTERVAL_MS = 12 * 60 * 60 * 1000L

    fun shouldRunAutomatic(nowMs: Long, lastCheckAtMs: Long): Boolean {
        if (lastCheckAtMs <= 0L) return true
        return nowMs - lastCheckAtMs >= INTERVAL_MS
    }
}

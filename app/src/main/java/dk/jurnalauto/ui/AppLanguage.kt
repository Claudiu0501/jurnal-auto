package dk.jurnalauto.ui

object AppLanguage {
    const val ROMANIAN = "ro"
    const val DANISH = "da"

    fun ui(raw: String?): String = if (raw == DANISH) DANISH else ROMANIAN

    fun export(raw: String?): String = when (raw) {
        ROMANIAN -> ROMANIAN
        DANISH -> DANISH
        else -> DANISH
    }
}

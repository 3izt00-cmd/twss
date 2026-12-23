package com.nuvio.app.features.reviews

/** A film as the member's own Letterboxd export names it. */
internal data class WatchlistFilm(val name: String, val year: String?, val addedOn: String?) {
    val key: String get() = "${name.plainTitle()}|${year.orEmpty()}"
}

internal fun String.plainTitle(): String = lowercase().filter(Char::isLetterOrDigit)

/** Accepts the export ZIP as it downloads, or the watchlist.csv from inside it. Null when it is neither. */
internal fun readLetterboxdWatchlist(file: ByteArray): List<WatchlistFilm>? {
    val isZip = file.size > 4 && file[0] == 'P'.code.toByte() && file[1] == 'K'.code.toByte()
    val text = if (isZip) readTextFromZip(file, "watchlist.csv") else file.decodeToString()
    val rows = csvRows((text ?: return null).removePrefix("\uFEFF"))
    val header = rows.firstOrNull()?.map { it.trim().lowercase() } ?: return null
    val name = header.indexOf("name")
    val year = header.indexOf("year")
    if (name < 0 || "letterboxd uri" !in header) return null
    val date = header.indexOf("date")
    return rows.drop(1).mapNotNull { row ->
        val title = row.getOrNull(name)?.trim().orEmpty()
        if (title.isEmpty()) return@mapNotNull null
        WatchlistFilm(
            name = title,
            year = row.getOrNull(year)?.trim()?.takeIf { it.matches(Regex("\\d{4}")) },
            addedOn = row.getOrNull(date)?.trim()?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) },
        )
    }.distinctBy { it.key }
}

internal fun csvRows(text: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val cell = StringBuilder()
    var quoted = false
    var at = 0
    fun endRow() {
        row += cell.toString()
        cell.clear()
        if (row.any(String::isNotEmpty)) rows += row
        row = mutableListOf()
    }
    while (at < text.length) {
        val char = text[at++]
        when {
            quoted && char == '"' && text.getOrNull(at) == '"' -> {
                cell.append('"')
                at++
            }
            char == '"' -> quoted = !quoted
            quoted -> cell.append(char)
            char == ',' -> {
                row += cell.toString()
                cell.clear()
            }
            char == '\n' -> endRow()
            char != '\r' -> cell.append(char)
        }
    }
    endRow()
    return rows
}

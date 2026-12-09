package com.empirerise.mobile

import android.content.Context

/** Offline UI localization. Save data and game rules are language-independent. */
internal object GameLocale {
    private var language = "ru"
    private val entries = linkedMapOf<String, Pair<String, String>>()

    fun initialize(context: Context, preferred: String) {
        language = preferred.takeIf { it in listOf("ru", "en", "es") } ?: "ru"
        entries.clear()
        try {
            context.assets.open("localization.tsv").bufferedReader().useLines { lines ->
                lines.drop(1).forEach { line ->
                    val columns = line.split('\t', limit = 3)
                    if (columns.size == 3) entries[columns[0]] = columns[1] to columns[2]
                }
            }
        } catch (_: Exception) {
            // Russian remains available even if a translation asset is missing.
        }
    }

    fun current(): String = language
    fun displayName(): String = when (language) {
        "en" -> "English"
        "es" -> "Español"
        else -> "Русский"
    }

    fun cycle(): String {
        language = when (language) {
            "ru" -> "en"
            "en" -> "es"
            else -> "ru"
        }
        return language
    }

    fun translate(source: String): String {
        if (language == "ru" || source.isEmpty()) return source
        val column = if (language == "en") 0 else 1
        entries[source]?.let { return if (column == 0) it.first else it.second }

        // Translate complete phrases first, then stable fragments in dynamic strings
        // such as "TURN 12 · WINTER" or "City founded: Novgorod".
        var result = source
        entries.entries.sortedByDescending { it.key.length }.forEach { (key, values) ->
            val translated = if (column == 0) values.first else values.second
            if (key.isNotEmpty() && result.contains(key)) result = result.replace(key, translated)
            val upperKey = key.uppercase()
            if (upperKey != key && result.contains(upperKey)) result = result.replace(upperKey, translated.uppercase())
        }
        return result
    }
}

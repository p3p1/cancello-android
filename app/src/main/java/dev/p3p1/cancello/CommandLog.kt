package dev.p3p1.cancello

import android.content.Context
import androidx.core.content.edit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Cronologia degli ultimi comandi, salvata sul telefono. */
object CommandLog {
    private const val PREFS = "casa_log"
    private const val KEY = "entries"
    private const val MAX_ENTRIES = 20
    private val format = SimpleDateFormat("dd/MM HH:mm", Locale.ITALY)

    fun add(context: Context, source: String, ok: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = prefs.getString(KEY, "").orEmpty().lines().filter { it.isNotBlank() }
        val entry = "${System.currentTimeMillis()}|$source|${if (ok) "ok" else "ko"}"
        prefs.edit { putString(KEY, (listOf(entry) + current).take(MAX_ENTRIES).joinToString("\n")) }
    }

    fun recent(context: Context, n: Int = 5): List<String> {
        val lines = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "").orEmpty().lines().filter { it.isNotBlank() }
        return lines.take(n).map { line ->
            val parts = line.split("|")
            if (parts.size != 3) {
                line
            } else {
                val label = if (parts[2] == "ok") "Aperto" else "Non riuscito"
                "${format.format(Date(parts[0].toLong()))} · ${parts[1]} · $label"
            }
        }
    }
}

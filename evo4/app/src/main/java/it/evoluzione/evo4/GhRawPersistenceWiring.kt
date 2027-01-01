package it.evoluzione.evo4

/**
 * Lotto 757 (E30-a): persistenza dello storico/ripresa grezzi
 * Google Health, estratta da MainActivity a comportamento
 * invariato.
 *
 * Passi 399/419/423: stesse SharedPreferences «evo4_ghraw»,
 * stesse chiavi (`failure_history`, `resume_$slot`,
 * `resume_outcome_$slot`), stessa semantica (record null =
 * chiave rimossa, nessun dato stantio) e stesso `apply()`.
 * Il provider delle prefs e' letto a ogni operazione, come
 * le lambda originali chiamavano getSharedPreferences a
 * ogni giro.
 */
class GhRawPersistence(
    private val prefs: () -> android.content.SharedPreferences,
) {
    fun loadFailureHistory(): String? =
        prefs().getString("failure_history", null)

    fun saveFailureHistory(raw: String) {
        prefs().edit().putString("failure_history", raw).apply()
    }

    fun loadResume(slot: String): String? =
        prefs().getString("resume_$slot", null)

    fun saveResume(slot: String, record: String?) {
        val edit = prefs().edit()
        if (record == null) edit.remove("resume_$slot") else edit.putString("resume_$slot", record)
        edit.apply()
    }

    /** Lotto 1000 (E129): record marche ultimo-aggiornamento (DirectRefreshLogic.SourceMarks). */
    fun loadSourceMarks(): String? =
        prefs().getString("source_marks", null)

    fun saveSourceMarks(record: String?) {
        val edit = prefs().edit()
        if (record == null) edit.remove("source_marks") else edit.putString("source_marks", record)
        edit.apply()
    }

    fun loadResumeOutcome(slot: String): String? =
        prefs().getString("resume_outcome_$slot", null)

    fun saveResumeOutcome(slot: String, record: String?) {
        val edit = prefs().edit()
        if (record == null) edit.remove("resume_outcome_$slot") else edit.putString("resume_outcome_$slot", record)
        edit.apply()
    }
}

package it.evoluzione.app.dev

// Recheck only recent eligible Pesi sessions on-screen, at a bounded interval.
// No automatic Cardio activity inference and no read for demos.
internal object WorkoutEnergyAutofillPolicy {
    private const val RECENT_MS = 24 * 60 * 60_000L
    private const val RETRY_MS = 5 * 60_000L

    fun eligible(kind: String, demo: Boolean, hasEstimate: Boolean, start: Long, end: Long,
                 now: Long, elapsedNow: Long, elapsedAttempt: Long?): Boolean {
        if (kind != "PESI" || demo || hasEstimate || start <= 0L || end <= start || end > now ||
            now - end > RECENT_MS || end - start !in 60_000L..28_800_000L) return false
        return elapsedAttempt == null || elapsedNow >= elapsedAttempt && elapsedNow - elapsedAttempt >= RETRY_MS
    }
}

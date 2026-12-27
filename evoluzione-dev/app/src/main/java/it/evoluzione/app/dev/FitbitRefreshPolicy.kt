package it.evoluzione.app.dev

/** Pure scheduling rules; never reads or sends health data. */
internal object FitbitRefreshPolicy {
    const val INTERVAL_MILLIS = 5 * 60_000L
    private const val WINDOW_MILLIS = 24 * 60 * 60_000L
    const val RESUME_THROTTLE_MILLIS = 30_000L

    data class Session(val id: String, val end: Long, val demo: Boolean, val resolved: Boolean)

    fun isRecent(session: Session, now: Long): Boolean =
        session.id.isNotBlank() && session.end > 0 && session.end <= now && now - session.end <= WINDOW_MILLIS

    fun pending(sessions: List<Session>, preferred: String?, now: Long, monotonic: Long,
                attempts: Map<String, Long>): List<String> =
        sessions.asSequence()
            .filter { isRecent(it, now) && !it.demo && !it.resolved }
            .filter { row -> attempts[row.id]?.let { monotonic < it || monotonic - it >= RESUME_THROTTLE_MILLIS } ?: true }
            .distinctBy { it.id }
            .sortedWith(compareByDescending<Session> { preferred == it.id }.thenByDescending { it.end })
            .take(3)
            .map { it.id }
            .toList()
}

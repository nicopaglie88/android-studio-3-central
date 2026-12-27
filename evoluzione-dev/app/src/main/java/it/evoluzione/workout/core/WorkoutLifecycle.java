package it.evoluzione.workout.core;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Immutable, data-free session transitions for the DEV activity.
 * Commit returned records together in one local DB transaction. A successful
 * analysis commits only if its revision is still current for that session.
 */
public final class WorkoutLifecycle {
    private WorkoutLifecycle() {}
    public enum Kind { PESI, CARDIO }
    public enum Goal { DIMAGRIMENTO, RESISTENZA, MOVIMENTO }
    public record Active(UUID id, Kind kind, String day, Goal goal, long startMs) {}
    public record Completed(Active session, long endMs, long analysisRevision) {
        public boolean contains(long sampleMs) {
            return sampleMs >= session.startMs() && sampleMs < endMs;
        }
    }
    public record Query(UUID sessionId, long revision, long fromInclusive, long toExclusive) {}
    public record Queued(Completed next, Query query) {}

    /** Validate before generating an ID. The caller must enforce atomic singleton active state. */
    public static Active start(
        Active current, Set<String> planDays, Kind kind, String day, Goal goal, long nowMs
    ) {
        if (current != null) throw new IllegalStateException("already_active");
        if (nowMs < 0 || kind == null) throw new IllegalArgumentException("bad_start");
        if (kind == Kind.PESI) {
            if (day == null || !planDays.contains(day) || goal != null)
                throw new IllegalArgumentException("invalid_plan_day");
        } else {
            if (day != null) throw new IllegalArgumentException("unexpected_day");
            if (goal == null) goal = Goal.DIMAGRIMENTO;
        }
        return new Active(UUID.randomUUID(), kind, day, goal, nowMs);
    }
    /** Unplanned Pesi uses the same local time window, but never requires a sheet label. */
    public static Active startUnplannedWeights(Active current, long nowMs) {
        if (current != null) throw new IllegalStateException("already_active");
        if (nowMs < 0) throw new IllegalArgumentException("bad_start");
        return new Active(UUID.randomUUID(), Kind.PESI, null, null, nowMs);
    }
    public static Completed finish(Active current, long endMs) {
        if (current == null || endMs <= current.startMs())
            throw new IllegalArgumentException("invalid_finish");
        return new Completed(current, endMs, 0);
    }
    public static Queued retryAnalysis(Completed current) {
        Objects.requireNonNull(current);
        long revision = Math.incrementExact(current.analysisRevision());
        var next = new Completed(current.session(), current.endMs(), revision);
        var query = new Query(next.session().id(), revision, next.session().startMs(), next.endMs());
        return new Queued(next, query);
    }
    public static boolean canCommit(Completed latest, Query request) {
        return latest != null && request != null &&
            latest.analysisRevision() > 0 &&
            latest.analysisRevision() == request.revision() &&
            latest.session().id().equals(request.sessionId()) &&
            latest.session().startMs() == request.fromInclusive() &&
            latest.endMs() == request.toExclusive();
    }
}

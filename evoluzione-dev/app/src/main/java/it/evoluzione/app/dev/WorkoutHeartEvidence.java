package it.evoluzione.app.dev;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.NavigableMap;

/**
 * Session measurement, not a medical assessment or a prediction of fat loss.
 * Coverage and display bands are product policy, not validated clinical cutoffs.
 */
final class WorkoutHeartEvidence {
    private static final long MAX_SAMPLE_GAP_MS = 30_000;
    enum Match { VERY_LOW, LOW, PARTIAL, IN_LINE, FULL, INSUFFICIENT }
    record Target(int lowBpm, int highBpm, long plannedZoneMs) {
        Target {
            if (lowBpm < 1 || highBpm > 300 || lowBpm >= highBpm || plannedZoneMs <= 0) {
                throw new IllegalArgumentException("Invalid explicit cardio target");
            }
        }
    }
    record Evidence(long observedMs, long sessionMs, long inZoneMs, int coveragePercent) {
        Match classify(Target target) {
            if (target == null || coveragePercent < 70 || observedMs == 0) return Match.INSUFFICIENT;
            double fraction = (double) inZoneMs / target.plannedZoneMs;
            if (fraction < .25) return Match.VERY_LOW;
            if (fraction < .50) return Match.LOW;
            if (fraction < .75) return Match.PARTIAL;
            if (fraction < 1) return Match.IN_LINE;
            return Match.FULL;
        }
    }

    /** Count time only between consecutive credible measurements. Never assume a gap was in-zone. */
    static Evidence estimate(Instant start, Instant end, NavigableMap<Instant, Long> samples, Target target) {
        long duration = Duration.between(start, end).toMillis();
        if (duration <= 0) return new Evidence(0, 0, 0, 0);
        Map.Entry<Instant, Long> previous = null;
        long observed = 0, inZone = 0;
        for (var entry : samples.subMap(start, true, end, false).entrySet()) {
            if (previous != null) {
                long gap = Duration.between(previous.getKey(), entry.getKey()).toMillis();
                if (gap > 0 && gap <= MAX_SAMPLE_GAP_MS) {
                    observed += gap;
                    // Conservative: count only adjacent measurements both in the planned zone.
                    if (target != null && inZone(previous.getValue(), target) && inZone(entry.getValue(), target)) {
                        inZone += gap;
                    }
                }
            }
            previous = entry;
        }
        int coverage = (int) Math.min(100, (100.0 * observed) / duration);
        return new Evidence(observed, duration, inZone, coverage);
    }
    private static boolean inZone(long bpm, Target target) { return bpm >= target.lowBpm && bpm <= target.highBpm; }
}

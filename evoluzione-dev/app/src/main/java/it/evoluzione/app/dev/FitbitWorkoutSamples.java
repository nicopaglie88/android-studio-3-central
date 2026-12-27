package it.evoluzione.app.dev;

import java.time.Instant;
import java.util.Objects;
import java.util.TreeMap;

/** Workouts only: retain in-range samples from the selected source. Do not infer training quality. */
final class FitbitWorkoutSamples {
    static final String ORIGIN = "com.fitbit.FitbitMobile";
    record Summary(int sampleCount, Long meanBpm, Long maxBpm, boolean conflictingSamples, long observedMillis, int coveragePercent) {}
    private final Instant start, end;
    private final TreeMap<Instant,Long> byTime = new TreeMap<>();
    private boolean conflicts;
    FitbitWorkoutSamples(Instant start, Instant end) {
        this.start = Objects.requireNonNull(start);
        this.end = Objects.requireNonNull(end);
        if (!end.isAfter(start)) throw new IllegalArgumentException("Invalid workout time window");
    }
    void add(String origin, Instant at, long bpm) {
        if (!ORIGIN.equals(origin) || at == null || at.isBefore(start) || !at.isBefore(end)) return;
        // Generic measurement sanity check, not a medical cutoff or target.
        if (bpm < 1 || bpm > 300) return;
        var previous = byTime.putIfAbsent(at, bpm);
        if (previous != null && previous != bpm) conflicts = true;
    }
    Summary finish() {
        if (byTime.isEmpty() || conflicts) return new Summary(byTime.size(), null, null, conflicts, 0, 0);
        var evidence = WorkoutHeartEvidence.estimate(start, end, byTime, null);
        return new Summary(byTime.size(), Math.round(byTime.values().stream().mapToLong(Long::longValue).average().orElseThrow()),
                byTime.values().stream().mapToLong(Long::longValue).max().orElseThrow(), false, evidence.observedMs(), evidence.coveragePercent());
    }
}

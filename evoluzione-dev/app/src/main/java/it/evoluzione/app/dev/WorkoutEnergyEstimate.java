package it.evoluzione.app.dev;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;

/**
 * An isolated active-energy ESTIMATE for the manually timed session, not a daily total.
 * Adapter supplies provenance verified against the user's selected impedance source.
 * Do not use the estimated band where the activity kind, effort category or weight is unknown.
 */
final class WorkoutEnergyEstimate {
    private static final long MAX_WEIGHT_AGE_SECONDS = 30L * 24 * 60 * 60;
    private static final long MAX_SESSION_SECONDS = 8L * 60 * 60;
    private static final long MIN_SESSION_SECONDS = 60;
    enum Activity {
        // 2024 Adult Compendium: 02054 / 02050 and 17190 / 17200 respectively.
        WEIGHTS_GENERAL_TO_VIGOROUS(3.5, 6.0),
        LEVEL_MODERATE_TO_BRISK_WALK(3.8, 4.8),
        UNKNOWN(0, 0);
        final double lowerMet, upperMet;
        Activity(double lowerMet, double upperMet) {
            this.lowerMet = lowerMet;
            this.upperMet = upperMet;
        }
    }
    record WeighIn(Instant time, double kilograms, boolean verifiedImpedanceSource) {}
    record ActiveRange(int lowerKcal, int upperKcal, Instant weightMeasuredAt) {}

    static ActiveRange estimate(Activity activity, Instant start, Instant end, Collection<WeighIn> measurements) {
        if (activity == null || activity == Activity.UNKNOWN || start == null || end == null || measurements == null)
            return null;
        long seconds = Duration.between(start, end).getSeconds();
        if (seconds < MIN_SESSION_SECONDS || seconds > MAX_SESSION_SECONDS) return null;
        WeighIn newest = null;
        boolean conflict = false;
        for (WeighIn m : measurements) {
            if (m == null || !m.verifiedImpedanceSource || m.time == null || m.time.isAfter(start)
                    || !Double.isFinite(m.kilograms) || m.kilograms < 20 || m.kilograms > 400
                    || Duration.between(m.time, start).getSeconds() > MAX_WEIGHT_AGE_SECONDS) continue;
            if (newest == null || m.time.isAfter(newest.time)) {
                newest = m;
                conflict = false;
            } else if (m.time.equals(newest.time) && m.kilograms != newest.kilograms) conflict = true;
        }
        if (newest == null || conflict) return null;
        // Approximate baseline oxygen consumption standard and ~5 kcal/L oxygen.
        // Subtract 1 MET before calculating; never use the daily Fitbit BMR here.
        double factor = 3.5 * newest.kilograms / 200.0 * (seconds / 60.0);
        int lowRoundedOut = (int) (5 * Math.floor((activity.lowerMet - 1) * factor / 5));
        int highRoundedOut = (int) (5 * Math.ceil((activity.upperMet - 1) * factor / 5));
        return new ActiveRange(lowRoundedOut, highRoundedOut, newest.time);
    }

    private WorkoutEnergyEstimate() {}
}

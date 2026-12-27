package it.roadpilot.preview;

import java.util.Objects;
import java.util.concurrent.TimeUnit;
import static it.roadpilot.preview.PreviewGate.*;

/**
 * Combines the validated local catalog and preview coordinator. All calls are on the
 * host/UI thread. This is a gate for preview only; it cannot start navigation.
 */
public final class ParkedRouteSelection {
    public enum Result { REQUESTED, PARK_REQUIRED, REFRESH_DESTINATIONS, LOCATION_UNAVAILABLE }
    public record Position(Point point, long elapsedNanos, double accuracyMeters) {}
    private final PreviewCoordinator coordinator;
    private final long maxAgeNanos;
    private final double maxAccuracyMeters;
    private Host host=Host.UNKNOWN;
    private LocalDestinations places;

    public ParkedRouteSelection(PreviewCoordinator coordinator, LocalDestinations places,
                               long maxAgeSeconds, double maxAccuracyMeters) {
        this.coordinator=Objects.requireNonNull(coordinator);
        this.places=Objects.requireNonNull(places);
        if (maxAgeSeconds < 1 || maxAgeSeconds > 120 || !Double.isFinite(maxAccuracyMeters)
                || maxAccuracyMeters<=0) throw new IllegalArgumentException("limits");
        this.maxAgeNanos=TimeUnit.SECONDS.toNanos(maxAgeSeconds);
        this.maxAccuracyMeters=maxAccuracyMeters;
    }
    public void hostChanged(Host state) {
        host = state==null ? Host.UNKNOWN : state;
        coordinator.hostChanged(host);
    }
    public void replaceDestinations(LocalDestinations next) {
        this.places=Objects.requireNonNull(next);
        coordinator.cancel();
    }
    public Result choose(long catalogRevision, String id, Position fix, long nowElapsedNanos) {
        if (host != Host.PARKED) return Result.PARK_REQUIRED;
        var place=places.resolve(catalogRevision,id);
        if(place==null) {coordinator.cancel(); return Result.REFRESH_DESTINATIONS;}
        if(fix==null || nowElapsedNanos<0 || fix.elapsedNanos<0 || fix.elapsedNanos>nowElapsedNanos ||
           nowElapsedNanos-fix.elapsedNanos>maxAgeNanos || !Double.isFinite(fix.accuracyMeters) ||
           fix.accuracyMeters<=0 || fix.accuracyMeters>maxAccuracyMeters || PreviewGate.segment(fix.point)==null) {
            coordinator.cancel(); return Result.LOCATION_UNAVAILABLE;
        }
        coordinator.select(fix.point(),place.point());
        return Result.REQUESTED; // Result of lookup remains asynchronous.
    }
}

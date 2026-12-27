package it.roadpilot.preview;

import java.util.ArrayList;
import java.util.List;

/**
 * Evidence of position on one already validated route, not a navigation session.
 * Never returns an instruction, chooses a new route, or infers road direction.
 */
public final class RoutePositionEvidence {
    private static final long SECOND = 1_000_000_000L;
    private static final double M_PER_DEGREE = 111_195.0;
    private final List<Segment> segments;
    private long newest;
    private Match previous;

    public record Fix(PreviewGate.Point point, long elapsedNanos, double accuracyM, boolean mock) {}
    public record Evidence(double alongM, double distanceM) {}
    private record Segment(PreviewGate.Point from, PreviewGate.Point to, double lngScale, double runM, double lengthM) {}
    private record Projection(double offsetM, double alongM) {}
    private record Match(Projection point, long time, double accuracy) {}

    public RoutePositionEvidence(List<PreviewGate.Point> verifiedPath) {
        if (verifiedPath == null || verifiedPath.size() < 2 || verifiedPath.size() > 40_000)
            throw new IllegalArgumentException("Invalid route size");
        var valid = new ArrayList<Segment>();
        double cumulative = 0;
        for (int i = 1; i < verifiedPath.size(); ++i) {
            var a = verifiedPath.get(i - 1);
            var b = verifiedPath.get(i);
            if (PreviewGate.segment(a) == null || PreviewGate.segment(b) == null ||
                Math.abs(a.lat()-b.lat()) >= .05 || Math.abs(a.lon()-b.lon()) >= .05)
                throw new IllegalArgumentException("Invalid route segment");
            var scale = M_PER_DEGREE * Math.cos(Math.toRadians((a.lat()+b.lat())/2));
            var length = Math.hypot((b.lat()-a.lat())*M_PER_DEGREE, (b.lon()-a.lon())*scale);
            if (length <= 0.01) continue;
            valid.add(new Segment(a, b, scale, cumulative, length));
            cumulative += length;
        }
        if (valid.isEmpty()) throw new IllegalArgumentException("Empty route");
        segments = List.copyOf(valid);
    }

    /** Caller uses elapsed realtime, discards evidence on stop, permission loss, or route replacement. */
    public Evidence observe(Fix fix, long nowElapsedNanos) {
        if (fix == null || fix.mock || fix.elapsedNanos <= newest || fix.elapsedNanos <= 0 ||
            nowElapsedNanos < fix.elapsedNanos || nowElapsedNanos - fix.elapsedNanos > 5 * SECOND ||
            !Double.isFinite(fix.accuracyM) || fix.accuracyM <= 0 || fix.accuracyM > 20 ||
            PreviewGate.segment(fix.point) == null) {
            previous = null;
            return null;
        }
        newest = fix.elapsedNanos;
        var projection = project(fix.point, fix.accuracyM);
        if (projection == null) {
            previous = null;
            return null;
        }
        var prior = previous;
        previous = new Match(projection, fix.elapsedNanos, fix.accuracyM);
        if (prior == null) return null;
        var dt = fix.elapsedNanos - prior.time;
        if (dt < SECOND / 4) {
            previous = prior;
            return null;
        }
        if (dt > 10 * SECOND) return null;
        double delta = projection.alongM - prior.point.alongM;
        double uncertainty = Math.max(10, Math.min(20, fix.accuracyM + prior.accuracy));
        if (delta < -uncertainty || delta > uncertainty + 55 * (dt / (double) SECOND)) {
            previous = null;
            return null;
        }
        return new Evidence(projection.alongM, projection.offsetM);
    }

    private Projection project(PreviewGate.Point p, double accuracy) {
        Projection best = null;
        for (var seg : segments) {
            var candidate = project(p, seg);
            if (best == null || candidate.offsetM < best.offsetM) best = candidate;
        }
        if (best == null || best.offsetM > Math.max(8, Math.min(18, accuracy + 4))) return null;
        // Two similarly plausible branches well apart in route order could mean
        // a hairpin, crossing, or parallel lanes. Suppress rather than guess.
        for (var seg : segments) {
            var other = project(p, seg);
            if (Math.abs(other.alongM - best.alongM) > 45 &&
                other.offsetM <= best.offsetM + Math.max(4, accuracy)) return null;
        }
        return best;
    }

    private static Projection project(PreviewGate.Point p, Segment s) {
        var dx = (s.to.lon()-s.from.lon()) * s.lngScale;
        var dy = (s.to.lat()-s.from.lat()) * M_PER_DEGREE;
        var x = (p.lon()-s.from.lon()) * s.lngScale;
        var y = (p.lat()-s.from.lat()) * M_PER_DEGREE;
        var t = Math.max(0, Math.min(1, (x*dx+y*dy)/(s.lengthM*s.lengthM)));
        return new Projection(Math.hypot(x-t*dx, y-t*dy), s.runM+t*s.lengthM);
    }
}

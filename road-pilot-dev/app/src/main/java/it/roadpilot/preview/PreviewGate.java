package it.roadpilot.preview;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Pure state machine. Call on the same host/UI thread; run BRouter elsewhere.
 * A request is permission to compute an offline preview, not to guide. */
public final class PreviewGate {
    public enum Host { PARKED, RESTRICTED, UNKNOWN }
    public enum Status { READY, PARK_REQUIRED, INVALID_ENDPOINTS, MISSING_SEGMENT, OBSOLETE, NO_ROUTE, INVALID_GEOMETRY, PREVIEW }
    public record Point(double lat, double lon) {}
    public record Request(Point from, Point to) {}
    public record Decision(Status status, Request request, Set<String> missing) {}
    private Host host = Host.UNKNOWN;
    private Request pending;
    private List<Point> preview = List.of();
    public void updateHost(Host next) {
        host = next == null ? Host.UNKNOWN : next;
        if (host != Host.PARKED) cancel();
    }
    public void cancel() {
        pending = null;
        preview = List.of();
    }
    public List<Point> current() { return preview; }
    public Decision begin(Point from, Point to, Set<String> available) {
        cancel();
        if (host != Host.PARKED) return result(Status.PARK_REQUIRED);
        String a = segment(from), b = segment(to);
        if (a == null || b == null || same(from,to)) return result(Status.INVALID_ENDPOINTS);
        var missing = new HashSet<String>();
        if (!available.contains(a)) missing.add(a);
        if (!available.contains(b)) missing.add(b);
        if (!missing.isEmpty()) return new Decision(Status.MISSING_SEGMENT,null,Set.copyOf(missing));
        pending = new Request(from,to);
        return new Decision(Status.READY,pending,Set.of());
    }
    public Decision finish(Request token, List<Point> points, Set<String> available) {
        // Identity, not record equality, uniquely identifies each live request.
        if (token == null || token != pending) return result(Status.OBSOLETE);
        pending = null;
        if (points == null) return result(Status.NO_ROUTE);
        if (points.size()<2 || points.size()>40_000) return result(Status.INVALID_GEOMETRY);
        var validated = new ArrayList<Point>(points.size());
        var missing = new HashSet<String>();
        Point prior = null;
        boolean moved = false;
        for (Point p : points) {
            String tile = segment(p);
            if (tile == null) return result(Status.INVALID_GEOMETRY);
            if (prior != null) {
                if (Math.abs(prior.lat-p.lat)>=0.05 || Math.abs(prior.lon-p.lon)>=0.05)
                    return result(Status.INVALID_GEOMETRY);
                moved |= !same(prior,p);
            }
            if (!available.contains(tile)) missing.add(tile);
            validated.add(p);
            prior = p;
        }
        // Offline routing may snap to a road. Reject a route whose endpoints do
        // not correspond to this exact request, including a reversed route.
        if (!moved || distanceMeters(token.from(),validated.get(0))>75.0 ||
            distanceMeters(token.to(),validated.get(validated.size()-1))>75.0)
            return result(Status.INVALID_GEOMETRY);
        if (!missing.isEmpty()) return new Decision(Status.MISSING_SEGMENT,null,Set.copyOf(missing));
        preview = List.copyOf(validated);
        return result(Status.PREVIEW);
    }
    private static double distanceMeters(Point a,Point b) {
        double dy=Math.toRadians(b.lat-a.lat), dx=Math.toRadians(b.lon-a.lon);
        double h=Math.pow(Math.sin(dy/2),2)+Math.cos(Math.toRadians(a.lat))*
            Math.cos(Math.toRadians(b.lat))*Math.pow(Math.sin(dx/2),2);
        return 12_742_000*Math.asin(Math.sqrt(Math.max(0,Math.min(1,h))));
    }
    private static boolean same(Point a,Point b) { return a.lat==b.lat && a.lon==b.lon; }
    private static Decision result(Status s) { return new Decision(s,null,Set.of()); }
    static String segment(Point p) {
        if (p==null || !Double.isFinite(p.lat) || !Double.isFinite(p.lon) ||
            p.lat< -80 || p.lat>=85 || p.lon< -180 || p.lon>=180) return null;
        int x=(int)Math.floor(p.lon/5)*5, y=(int)Math.floor(p.lat/5)*5;
        return String.format(Locale.ROOT,"%s%d_%s%d.rd5",x<0?"W":"E",Math.abs(x),y<0?"S":"N",Math.abs(y));
    }
}

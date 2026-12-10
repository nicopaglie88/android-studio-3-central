package it.roadpilot.preview;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;
import static it.roadpilot.preview.PreviewGate.*;

/** Call on the same host/UI thread. This owns preview only, not guidance.
 * Results are delivered on that thread; worker must run off it. */
public final class PreviewCoordinator {
    @FunctionalInterface public interface OfflineRouter {
        List<Point> compute(Point from, Point to) throws Exception;
    }
    @FunctionalInterface public interface AnnotatedRouter {
        RoadRoutePreview compute(Point from, Point to) throws Exception;
    }
    public record Update(Status status, List<Point> preview, Set<String> missing, List<RoadRoutePreview.Hint> turns) {
        public Update(Status status, List<Point> preview, Set<String> missing) {
            this(status, preview, missing, List.of());
        }
    }
    private record Work(Request request) {}
    private final PreviewGate gate = new PreviewGate();
    private final AnnotatedRouter router;
    private final Executor worker, hostUi;
    private final Supplier<Set<String>> coverage;
    private final Consumer<Update> updates;
    private Work latest;
    private boolean busy;

    public PreviewCoordinator(OfflineRouter router, Executor worker, Executor hostUi,
        Supplier<Set<String>> coverage, Consumer<Update> updates) {
        this(plainGeometry(router), worker, hostUi, coverage, updates);
    }
    public static PreviewCoordinator withAnnotations(AnnotatedRouter router, Executor worker, Executor hostUi,
        Supplier<Set<String>> coverage, Consumer<Update> updates) {
        return new PreviewCoordinator(router, worker, hostUi, coverage, updates);
    }
    private static AnnotatedRouter plainGeometry(OfflineRouter router) {
        Objects.requireNonNull(router);
        return (a,b) -> {
            List<Point> shape = router.compute(a,b);
            return shape == null ? null : new RoadRoutePreview(shape, List.of());
        };
    }
    private PreviewCoordinator(AnnotatedRouter router, Executor worker, Executor hostUi,
        Supplier<Set<String>> coverage, Consumer<Update> updates) {
        this.router = Objects.requireNonNull(router);
        this.worker = Objects.requireNonNull(worker);
        this.hostUi = Objects.requireNonNull(hostUi);
        this.coverage = Objects.requireNonNull(coverage);
        this.updates = Objects.requireNonNull(updates);
    }
    public void hostChanged(Host host) {
        gate.updateHost(host);
        if (host != Host.PARKED) {
            latest = null;
            send(Status.PARK_REQUIRED, Set.of());
        }
    }
    public void cancel() {
        latest = null;
        gate.cancel();
        send(Status.OBSOLETE, Set.of());
    }
    public void select(Point from, Point to) {
        latest = null;
        var d = gate.begin(from, to, Set.copyOf(coverage.get()));
        if (d.status() == Status.READY) latest = new Work(d.request());
        send(d.status(), d.missing());
        dispatch();
    }
    private void dispatch() {
        if (busy || latest == null) return;
        var work = latest;
        busy = true;
        try {
            worker.execute(() -> {
                RoadRoutePreview route = null;
                try {
                    var r = work.request();
                    var computed = router.compute(r.from(), r.to());
                    if (computed != null) route = new RoadRoutePreview(List.copyOf(computed.getGeometry()), List.copyOf(computed.getHints()));
                } catch (Exception ignored) {
                    // Do not surface or log locations or provider diagnostics.
                }
                RoadRoutePreview result = route;
                hostUi.execute(() -> deliver(work, result));
            });
        } catch (RejectedExecutionException ignored) {
            deliver(work, null);
        }
    }
    private void deliver(Work work, RoadRoutePreview route) {
        busy = false;
        if (latest == work) {
            latest = null;
            var d = gate.finish(work.request(), route == null ? null : route.getGeometry(), Set.copyOf(coverage.get()));
            if (route != null && d.status() == Status.PREVIEW && route.getGeometry().equals(gate.current())) {
                updates.accept(new Update(Status.PREVIEW, gate.current(), d.missing(), checkedTurns(route)));
            } else send(d.status(), d.missing());
        }
        // While one request was running, retain only the last new selection.
        dispatch();
    }
    private static List<RoadRoutePreview.Hint> checkedTurns(RoadRoutePreview route) {
        int prior = -1;
        for (var hint : route.getHints()) {
            int index = hint.getRouteIndex();
            if (index <= prior || index >= route.getGeometry().size()) return List.of();
            prior = index;
        }
        return route.getHints();
    }
    private void send(Status status, Set<String> missing) {
        updates.accept(new Update(status, gate.current(), missing));
    }
}

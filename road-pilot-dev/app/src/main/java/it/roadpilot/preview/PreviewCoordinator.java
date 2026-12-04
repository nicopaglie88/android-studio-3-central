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
    public record Update(Status status, List<Point> preview, Set<String> missing) {}
    private record Work(Request request) {}
    private final PreviewGate gate = new PreviewGate();
    private final OfflineRouter router;
    private final Executor worker, hostUi;
    private final Supplier<Set<String>> coverage;
    private final Consumer<Update> updates;
    private Work latest;
    private boolean busy;

    public PreviewCoordinator(OfflineRouter router, Executor worker, Executor hostUi,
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
                List<Point> route = null;
                try {
                    var r = work.request();
                    var computed = router.compute(r.from(), r.to());
                    if (computed != null) route = List.copyOf(computed);
                } catch (Exception ignored) {
                    // Do not surface or log locations or provider diagnostics.
                }
                List<Point> result = route;
                hostUi.execute(() -> deliver(work, result));
            });
        } catch (RejectedExecutionException ignored) {
            deliver(work, null);
        }
    }
    private void deliver(Work work, List<Point> route) {
        busy = false;
        if (latest == work) {
            latest = null;
            var d = gate.finish(work.request(), route, Set.copyOf(coverage.get()));
            send(d.status(), d.missing());
        }
        // While one request was running, retain only the last new selection.
        dispatch();
    }
    private void send(Status status, Set<String> missing) {
        updates.accept(new Update(status, gate.current(), missing));
    }
}

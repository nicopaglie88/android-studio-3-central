package it.roadpilot.preview;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Offline catalog only. The Android UI obtains a selection through a parked-only
 * host action and revalidates the catalog revision before submitting the preview. */
public final class LocalDestinations {
    public record Place(String id, String label, PreviewGate.Point point) {}
    public record Result(long revision, List<Place> places) {}
    private record Entry(Place place, String searchable) {}
    private final long revision;
    private final List<Entry> entries;

    public LocalDestinations(long revision, List<Place> places) {
        if (revision < 1 || places == null || places.size() > 5_000)
            throw new IllegalArgumentException("bad_catalog");
        this.revision = revision;
        var ids = new HashSet<String>();
        var next = new ArrayList<Entry>();
        for (var p : places) {
            if (p == null || p.id() == null || !p.id().matches("[A-Za-z0-9._-]{1,60}") ||
                p.label() == null || p.label().isBlank() || p.label().length()>100 ||
                p.label().codePoints().anyMatch(x -> Character.isISOControl(x) || Character.getType(x)==Character.FORMAT) ||
                PreviewGate.segment(p.point()) == null || !ids.add(p.id()))
                throw new IllegalArgumentException("invalid_place");
            next.add(new Entry(p, normalize(p.label())));
        }
        next.sort(Comparator.comparing(Entry::searchable).thenComparing(e -> e.place().id()));
        this.entries = List.copyOf(next);
    }
    public Result find(String label, int limit) {
        if (limit < 1 || limit > 20 || label == null || label.length() > 100)
            return new Result(revision, List.of());
        String q=normalize(label);
        if (q.length()<2) return new Result(revision, List.of());
        var matched = new ArrayList<Place>();
        for (Entry e:entries) {
            if (e.searchable().contains(q)) matched.add(e.place());
            if (matched.size()==limit) break;
        }
        return new Result(revision, List.copyOf(matched));
    }
    public Place resolve(long revision, String id) {
        if (revision != this.revision || id == null) return null;
        return entries.stream().map(Entry::place).filter(p->Objects.equals(id,p.id())).findFirst().orElse(null);
    }
    private static String normalize(String s) {
        // Android ICU rejects Java's inline Unicode-character-class flag (?U).
        String clean = Normalizer.normalize(s, Normalizer.Form.NFKD).replaceAll("\\p{M}+", "")
            .toLowerCase(Locale.ROOT);
        StringBuilder out = new StringBuilder(clean.length());
        boolean pendingSpace = false;
        for (int i = 0; i < clean.length();) {
            int cp = clean.codePointAt(i);
            i += Character.charCount(cp);
            if (Character.isWhitespace(cp) || Character.isSpaceChar(cp) || cp == 0x85) {
                pendingSpace = out.length() > 0;
            } else {
                if (pendingSpace) out.append(' ');
                out.appendCodePoint(cp);
                pendingSpace = false;
            }
        }
        return out.toString();
    }
}

package it.evoluzione.app.dev;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Only retains recognized headings, never the exercises or source attachment. */
final class WorkoutPlanDays {
    private static final Pattern LETTER = Pattern.compile("^giorno\\s+([a-z])(?:\\s*[:–—-].*|\\s*)$");
    private static final Pattern DAY = Pattern.compile("^(?:giorno\\s+)?(lunedi|martedi|mercoledi|giovedi|venerdi|sabato|domenica)(?:\\s*[:–—-].*|\\s*)$");
    private static final Map<String,String> NAMES = Map.of("lunedi","Lunedì","martedi","Martedì","mercoledi","Mercoledì","giovedi","Giovedì","venerdi","Venerdì","sabato","Sabato","domenica","Domenica");
    static List<String> parse(String text) {
        if (text == null || text.length() > 32768) return List.of();
        var out = new LinkedHashSet<String>();
        for (String line : text.split("\\R", 1001)) {
            var name = Normalizer.normalize(line.strip().replace("\uFEFF","").replace('\u00a0',' '), Normalizer.Form.NFKD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
            var letter = LETTER.matcher(name);
            var day = DAY.matcher(name);
            if(letter.matches()) out.add("Giorno "+letter.group(1).toUpperCase(Locale.ROOT));
            else if(day.matches()) out.add(NAMES.get(day.group(1)));
        }
        // "Giorno A" and "Lunedì" can denote the same workout; never silently combine
        // mixed naming conventions into extra choices.
        if (out.stream().anyMatch(x->x.startsWith("Giorno ")) && out.stream().anyMatch(x->!x.startsWith("Giorno "))) return List.of();
        return new ArrayList<>(out);
    }
}

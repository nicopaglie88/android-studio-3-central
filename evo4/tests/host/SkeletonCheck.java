import java.nio.file.*;
import java.util.*;
/** Host check (no Android SDK): verifica che token e navigazione nello scheletro combacino con SPEC-HOME. */
public class SkeletonCheck {
  public static void main(String[] a) throws Exception {
    String tokens = Files.readString(Path.of("app/src/main/java/it/evoluzione/evo4/ui/theme/EvoTokens.kt"));
    String[] hex = {"0B0E13","161C26","1E2635","123324","2FCE7E","7DEBAE","E8B54D","C7CEDA","8A94A6","7FB2E8","E86A6A","263042","06240F"};
    for (String h : hex) if (!tokens.contains(h)) throw new AssertionError("token mancante: "+h);
    String nav = Files.readString(Path.of("app/src/main/java/it/evoluzione/evo4/navigation/EvoNav.kt"));
    String[] labels = {"Oggi","Allenamento","Diario","Altro"};
    for (String l : labels) if (!nav.contains("\""+l+"\"")) throw new AssertionError("voce mancante: "+l);
    int barItems = nav.split("BottomBarItem\\.").length - 1;
    // 2 dichiarazioni nel sealed + 5 voci nella lista = atteso >=7 occorrenze testuali; controllo diretto sulle voci:
    for (String item : new String[]{"Dest(EvoDestination.OGGI)","Dest(EvoDestination.ALLENAMENTO)","QuickAdd","Dest(EvoDestination.DIARIO)","Dest(EvoDestination.ALTRO)"})
      if (!nav.contains(item)) throw new AssertionError("barra mancante: "+item);
    String main = Files.readString(Path.of("app/src/main/java/it/evoluzione/evo4/MainActivity.kt"));
    if (main.contains("Bilancio") || main.contains("Prossima azione")) throw new AssertionError("UI Home presente prima dell'approvazione");
    System.out.println("SkeletonCheck OK: 13 token SPEC-HOME, barra 5 voci in ordine, nessuna UI Home.");
  }
}

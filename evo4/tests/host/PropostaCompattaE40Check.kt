import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.ui.foodchat.parseFoodChat
import java.io.File

fun ck741(cond: Boolean, msg: String) { if (!cond) throw AssertionError("PropostaCompattaE40Check: $msg") }

/**
 * Lotto 741 (E40 giro 2, feedback campo di Nicola sulla 971,
 * 2026-12-27 17:05, screenshot suo): la scheda proposta nello
 * stato «senza valori» occupava quasi tutto lo schermo (testo
 * lungo + 4 campi manuali sempre aperti con etichette spezzate).
 * Ora: testi brevi a una riga, campi manuali dietro il tocco
 * «Inserisci i valori a mano ›» con etichette corte e
 * intestazione unica «Valori per 100 g»; ricerca in rete sempre
 * visibile. Nessuna funzione persa (spostamento dichiarato).
 */
fun main() {
    val catalog = listOf(FoodItemRecord("Riso", 100.0, "g", 130.0, 2.7, 28.0, 0.3, null, null))
    val parse = parseFoodChat("skyr lidl 200 g", catalog)
    ck741(parse.lines.size == 1 && !parse.lines[0].ready, "riga senza valori attesa: $parse")
    val st = parse.lines[0].statusText
    ck741(st == "NON trovato nel database: cerca in rete (Open Food Facts) o inserisci i valori a mano",
        "stato riga breve e onesto: «$st»")
    ck741(st.length <= 100, "stato riga a una riga breve (${st.length} caratteri)")
    ck741(parse.statusText.length <= 95, "stato riepilogo breve: «${parse.statusText}» (${parse.statusText.length})")
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatScreen.kt").readText()
    ck741(screen.contains("Inserisci i valori a mano ›"), "voce per aprire i campi manuali presente")
    ck741(screen.contains("if (manualOpen)"), "campi manuali resi solo se aperti")
    ck741(screen.contains("\"Valori per 100 g\""), "intestazione unica per-100g presente")
    ck741(!screen.contains("kcal/100g") || screen.contains("kcal/100g ·"),
        "etichetta lunga kcal/100g non piu' nei campi manuali")
    ck741(!screen.contains("Text(\"P/100g\")") && !screen.contains("Text(\"C/100g\")") && !screen.contains("Text(\"G/100g\")"),
        "etichette campi corte (P/C/G), non piu' spezzate")
    ck741(screen.contains("CERCA SU OPEN FOOD FACTS"), "ricerca in rete sempre visibile")
    ck741(screen.contains("Salva valori"), "salvataggio valori manuali conservato")
    ck741(screen.contains("onSetManual(index"), "cablaggio inserimento manuale conservato")
    println("PropostaCompattaE40Check OK")
}

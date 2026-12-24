package it.evoluzione.evo4.ui.foodchat

/**
 * CORREZIONE PASSO 483 — CARD CHAT ALIMENTI NEL DIARIO CHE NON COMPARE
 * (collaudo reale di Nicola, 2026-12-24 08:39, foto del Diario sulla
 * build 798; diagnosi verificata nel codice dalla chat principale):
 * la card «Chat alimenti» si rende SOLO se lo stato del ViewModel non
 * e' null, e lo stato veniva pubblicato SOLO alla fine di load(), DOPO
 * l'intera sync storica paginata (pagine da 10 con ritentativi e attese
 * crescenti). Sulla rete lato app di Nicola (instabile verso Supabase,
 * fenomeno noto) la sync dura minuti o resta appesa: la card restava
 * invisibile e per Nicola la chat «non c'e'».
 *
 * Regole di questa logica pura (provate su host):
 * - l'ORDINE di pubblicazione e' fisso: prima lo stato LOCALE (costruito
 *   dai dati gia' sul telefono), poi la sync, poi lo stato aggiornato;
 * - lo stato locale iniziale e' SEMPRE pubblicabile (mai null): la card
 *   compare subito all'apertura del Diario;
 * - i testi di fase sono onesti e distinti: sync in corso (catalogo
 *   locale gia' utilizzabile), backend non collegato, sync fallita
 *   (rete) — mai un fallimento presentato come catalogo vuoto, mai la
 *   card nascosta o azzerata da un errore di sync.
 * Nessuna rete, nessun Android API in questo file.
 */
object FoodChatLoadLogic {

    /** Fasi del load nell'ordine obbligato di pubblicazione. */
    val publishOrder: List<String> = listOf("LOCAL_STATE", "HISTORY_SYNC", "UPDATED_STATE")

    /** Testo della fase iniziale: stato locale pubblicato PRIMA della sync. */
    fun initialSyncText(catalogSize: Int): String =
        "Sync storico in corso: catalogo dai dati gia' sul telefono ($catalogSize alimenti) — la chat e' subito utilizzabile"

    /** Backend non collegato: solo dati locali, dichiarato. */
    fun notConnectedText(catalogSize: Int): String =
        "Backend non collegato: catalogo dai soli dati gia' sul telefono ($catalogSize alimenti)"

    /** Sync fallita (rete/timeout): la card resta, col catalogo locale. */
    fun syncFailedText(catalogSize: Int): String =
        "Sync storico non riuscita (rete): catalogo dai dati gia' sul telefono ($catalogSize alimenti) — la chat resta utilizzabile"
}

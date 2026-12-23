import it.evoluzione.evo4.ui.widget.DeclaredWidgetData
import it.evoluzione.evo4.ui.widget.WidgetShortcutRoutes
import it.evoluzione.evo4.ui.widget.WidgetShortcutsSpec
import it.evoluzione.evo4.ui.widget.WidgetShortcutsStore
import it.evoluzione.evo4.ui.widget.buildWidgetShortcutsState
import it.evoluzione.evo4.ui.widget.buildWidgetShortcutsUiState
import it.evoluzione.evo4.ui.widget.parseDeclaredRoutes
import it.evoluzione.evo4.ui.widget.parseWidgetData
import it.evoluzione.evo4.ui.widget.parseWidgetDouble
import it.evoluzione.evo4.ui.widget.parseWidgetLong
import it.evoluzione.evo4.ui.widget.persistWidgetShortcutsData
import it.evoluzione.evo4.ui.widget.serializeDeclaredRoutes
import it.evoluzione.evo4.ui.widget.serializeWidgetData
import it.evoluzione.evo4.ui.widget.setDeclaredWidgetData
import it.evoluzione.evo4.ui.widget.setDeclaredWidgetRoute

private val allRoutes = WidgetShortcutRoutes

private fun fullData() = DeclaredWidgetData(
    deltaKcal = -350.0, totalSteps = 12000, cardioSteps = 4000, dailySteps = 8000,
    stepsSource = "Health Connect", stepsTimeLabel = "alle 12:30",
    nextActionTitle = "Inizia Allenamento A", nextActionRoute = "allenamento",
)

fun main() {
    check(WidgetShortcutsSpec.size == 4 && WidgetShortcutsSpec.map { it.route } ==
        listOf("oggi", "allenamento", "diario", "evoluzione")) {
        "struttura: 4 scorciatoie ancorate a rotte reali della barra principale" }

    val full = buildWidgetShortcutsState(fullData(), allRoutes)
    check(full.contentComplete && full.widgetProviderConnected) {
        "scenario completo dichiarato: contenuti completi e provider widget reale collegato dal passo 343: ${full.statusText}" }
    check(full.deltaReady && full.stepsReady && full.nextActionReady && full.readyShortcuts == 4 && full.rejectedCount == 0) {
        "completo: delta, passi con fonte/ora, prossima azione e 4/4 scorciatoie pronti" }
    check(full.items.first { it.id == "delta" }.statusText.contains("−350 kcal")) {
        "completo: delta con segno unico Home formattato" }
    check(full.items.first { it.id == "passi" }.statusText.contains("cardio 4.000") &&
        full.items.first { it.id == "passi" }.statusText.contains("Health Connect")) {
        "completo: split cardio/quotidiani dichiarato e fonte visibile" }
    check(full.statusText.contains("provider widget Android reale collegato dal passo 343")) {
        "completo: lo stato dichiara il provider reale collegato (EvoWidgetProvider)" }

    val noSplit = buildWidgetShortcutsState(fullData().copy(cardioSteps = null, dailySteps = null), allRoutes)
    check(noSplit.stepsReady && noSplit.contentComplete &&
        !noSplit.items.first { it.id == "passi" }.statusText.contains("cardio")) {
        "senza split dichiarato: passi pronti senza split inventato" }

    val mixed = buildWidgetShortcutsState(
        DeclaredWidgetData(deltaKcal = Double.NaN, totalSteps = -5, nextActionTitle = "Pasto", nextActionRoute = "boh"),
        setOf("oggi", "boh"),
    )
    check(!mixed.contentComplete && !mixed.deltaReady && !mixed.stepsReady && !mixed.nextActionReady) {
        "misto: delta non finito, passi negativi e rotta azione sconosciuta mai corretti ne' mappati: ${mixed.statusText}" }
    check(mixed.rejectedCount == 4 && mixed.readyShortcuts == 1) {
        "misto: 4 rifiuti conteggiati (delta, passi, rotta azione, rotta scorciatoia sconosciuta), 1 sola scorciatoia reale" }

    val incoherent = buildWidgetShortcutsState(
        fullData().copy(cardioSteps = 5000), allRoutes)
    check(!incoherent.stepsReady && incoherent.rejectedCount == 1) {
        "split incoerente con il totale: passi rifiutati conteggiati, mai corretti" }

    val noSource = buildWidgetShortcutsState(fullData().copy(stepsSource = null), allRoutes)
    check(!noSource.stepsReady && noSource.rejectedCount == 0 && !noSource.contentComplete) {
        "passi senza fonte: NON pronti e mai attribuiti, senza rifiuto (dato solo incompleto dichiarato)" }

    val empty = buildWidgetShortcutsState(DeclaredWidgetData(), emptySet())
    check(!empty.contentComplete && !empty.deltaReady && !empty.stepsReady && !empty.nextActionReady &&
        empty.readyShortcuts == 0 && empty.rejectedCount == 0) {
        "vuoto onesto: nessun contenuto dichiarato ne' inventato: ${empty.statusText}" }

    check(parseWidgetData(serializeWidgetData(fullData())) == fullData()) { "roundtrip dati widget esatto" }
    check(parseWidgetData("NaN|abc|-1||||||||") == DeclaredWidgetData()) {
        "parse tollerante: campi corrotti/non finiti lasciati NON dichiarati, mai corretti" }
    check(parseWidgetData(null).deltaKcal == null && parseWidgetData("").totalSteps == null) { "parse vuoto onesto" }
    check(parseDeclaredRoutes(serializeDeclaredRoutes(allRoutes)) == allRoutes) { "roundtrip rotte esatto" }
    check(parseDeclaredRoutes("oggi,boh,diario") == setOf("oggi", "diario")) {
        "parse rotte tollerante: sconosciute saltate, mai mappate" }

    println("WidgetShortcutsCheck OK: contenuti widget (delta con segno unico, passi con fonte/ora e split solo se dichiarato, prossima azione) e 4 scorciatoie su rotte reali derivati dai soli dati dichiarati, valori non finiti/negativi/incoerenti e rotte sconosciute rifiutati conteggiati mai corretti ne' mappati, provider widget Android reale collegato dal passo 343 (EvoWidgetProvider)")

    // --- Stato schermata (passo 188) ---
    val uiFull = buildWidgetShortcutsUiState(fullData(), allRoutes)
    check(uiFull.widget.contentComplete && uiFull.widgetProviderConnected && uiFull.widget.widgetProviderConnected) {
        "schermata: contenuti dichiarati completi con provider widget reale collegato dal passo 343" }
    val sep = setDeclaredWidgetData(fullData(), fullData().copy(stepsSource = "Health|Connect"))
    check(sep.reason != null && sep.data == fullData()) { "schermata: campo con separatore rifiutato senza modifiche, mai riscritto" }
    val routeUnk = setDeclaredWidgetRoute(allRoutes, "boh", true)
    check(routeUnk.reason != null && routeUnk.routes == allRoutes) { "schermata: rotta sconosciuta rifiutata senza modifiche, mai mappata" }
    val routeAdd = setDeclaredWidgetRoute(setOf("oggi"), "diario", true)
    check(routeAdd.reason == null && routeAdd.routes == setOf("oggi", "diario")) { "schermata: rotta reale dichiarata presente" }
    val routeRem = setDeclaredWidgetRoute(allRoutes, "oggi", false)
    check(routeRem.reason == null && routeRem.routes == allRoutes - "oggi") { "schermata: rotta dichiarata rimossa" }
    check(parseWidgetDouble("−12,5".replace('−', '-')) == -12.5 && parseWidgetDouble("") == null &&
        parseWidgetDouble("abc") == null && parseWidgetLong("12000") == 12000L && parseWidgetLong("1.5") == null) {
        "schermata: parse numeri dichiarati tollerante (virgola decimale), non numerici mai corretti" }
    var storedData: String? = null
    var storedRoutes: String? = null
    val fakeStore = object : WidgetShortcutsStore {
        override fun readDataRaw(): String? = storedData
        override fun writeDataRaw(raw: String) { storedData = raw }
        override fun readRoutesRaw(): String? = storedRoutes
        override fun writeRoutesRaw(raw: String) { storedRoutes = raw }
    }
    val persisted = persistWidgetShortcutsData(fakeStore, fullData(), allRoutes)
    check(persisted.savedMessage != null && parseWidgetData(fakeStore.readDataRaw()) == fullData() &&
        parseDeclaredRoutes(fakeStore.readRoutesRaw()) == allRoutes) {
        "schermata: salvataggio via store con rilettura esatta di dati e rotte" }
    println("WidgetShortcutsScreenCheck OK: stato schermata con contenuti derivati dai soli dati dichiarati e provider widget reale collegato dal passo 343, campi con separatore e rotte sconosciute rifiutati senza modifiche, salvataggio via store con rilettura esatta")
}

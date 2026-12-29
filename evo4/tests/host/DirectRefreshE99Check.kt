import it.evoluzione.evo4.data.remote.DirectRefreshLogic

/** Lotto 911 (E99, scheda n. 21): orario dell'ultimo aggiornamento dati esposto dal canale — valori veri E82 riportati dalla chat 2 (2026-12-29). */
fun main() {
    val body = """{"stato":"aggiornato","fase":"fatto","tipi_fatti":11,"tipi_totali":11,"punti":7234,"durata_ms":16000,"ultimi_punti":{"heart-rate":"2026-12-28T11:26:50Z","steps":"2026-12-28T18:58:18Z","sleep":"2026-12-27T21:59:00Z"},"zepp":{"ultima_pesata":"2026-12-26T08:03:07Z"},"freschezza_elaborazione":"2026-12-29T07:30:00Z"}"""
    val s = DirectRefreshLogic.parseResponse(200, body)
    // Il piu' recente tra le tre fonti: elaborazione 29/12 07:30Z = 08:30 a Roma.
    check(DirectRefreshLogic.lastSourceTimeText(s) == "08:30") { "orario: ${DirectRefreshLogic.lastSourceTimeText(s)}" }

    // Solo ultimi_punti: vince il punto piu' recente (steps 18:58Z = 19:58).
    val onlyPoints = DirectRefreshLogic.parseResponse(200,
        """{"stato":"aggiornato","ultimi_punti":{"steps":"2026-12-28T18:58:18Z","sleep":"2026-12-27T21:59:00Z"}}""")
    check(DirectRefreshLogic.lastSourceTimeText(onlyPoints) == "19:58") { "solo punti: ${DirectRefreshLogic.lastSourceTimeText(onlyPoints)}" }

    // Solo pesata Zepp: 08:03Z = 09:03.
    val onlyZepp = DirectRefreshLogic.parseResponse(200,
        """{"stato":"aggiornato","zepp":{"ultima_pesata":"2026-12-26T08:03:07Z"}}""")
    check(DirectRefreshLogic.lastSourceTimeText(onlyZepp) == "09:03") { "solo zepp: ${DirectRefreshLogic.lastSourceTimeText(onlyZepp)}" }

    // Assenti o malformati: null, mai un'ora inventata.
    val plain = DirectRefreshLogic.parseResponse(200, """{"stato":"aggiornato","punti":10}""")
    check(DirectRefreshLogic.lastSourceTimeText(plain) == null) { "assenti -> null" }
    val bad = DirectRefreshLogic.parseResponse(200,
        """{"stato":"aggiornato","ultimi_punti":{"steps":"non-una-data"},"freschezza_elaborazione":"ieri"}""")
    check(DirectRefreshLogic.lastSourceTimeText(bad) == null) { "malformati -> null" }
    println("DirectRefreshE99Check OK: max tra punti/elaborazione/pesata in HH:mm Rome; assenti/malformati = null")
}

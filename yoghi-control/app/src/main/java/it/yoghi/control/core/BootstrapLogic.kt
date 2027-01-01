package it.yoghi.control.core

// Control 2.0 · Riaccensione guidata (mockup 76 approvato) — logica PURA
// dei 7 passi. Bozza delegata al Ponte (Groq, classe D, run
// 20270101T172516-45579-c3cb) su specifica di questa linea e VERIFICATA
// in casa caso per caso (testi, sequenza, dettagli dinamici, sintesi);
// adozione con avvolgimento in object secondo lo stile di casa.
// I passi 5 e 6 non hanno segnale leggibile in app in v1: mai FATTO
// inventati (etichette oneste S2).
/**
 * Stato di avanzamento di un passo di bootstrap.
 */
enum class StatoPasso { FATTO, IN_CORSO, SERVE_TUO_TOCCO, DA_FARE }

/**
 * Segnali disponibili dall'applicazione.
 */
data class SegnaliBootstrap(
    val accessoFatto: Boolean,
    val remoteInstallato: Boolean,
    val ponteRisponde: Boolean,
    val altreAppInstallate: Int,
    val altreAppTotali: Int,
    val consensoAccessibilitaNoto: Boolean, // sempre false in v1
    val controlloFinaleFatto: Boolean,
)

/**
 * Rappresentazione di un singolo passo del bootstrap.
 */
data class PassoBootstrap(
    val numero: Int,
    val titolo: String,
    val dettaglio: String,
    val stato: StatoPasso,
)

object BootstrapLogic {

    /**
     * Calcola la lista dei 7 passi a partire dai segnali.
     */
    fun passi(s: SegnaliBootstrap): List<PassoBootstrap> {
    val lista = mutableListOf<PassoBootstrap>()
    var tuttiPrecedentiFatti = true

    for (i in 1..7) {
        // titolo e dettaglio di base
        val titolo = when (i) {
            1 -> "YOGHI installata"
            2 -> "Accesso fatto"
            3 -> "Yoghi Remote attivo"
            4 -> "Installo le altre app"
            5 -> "Consenso accessibilità di Remote"
            6 -> "Collego il Fitbit"
            7 -> "Controllo finale"
            else -> ""
        }

        val dettaglioBase = when (i) {
            1 -> "L'app da cui parte tutto il resto"
            2 -> "Il tuo account, i tuoi dati ritrovati"
            3 -> "Yoghi può lavorare sul telefono da solo"
            4 -> "EVO e le altre, in silenzio, una a una"
            5 -> "Questo lo puoi dare solo tu, una volta sola. Ti porto io sulla pagina giusta."
            6 -> "Ri-associazione al nuovo telefono"
            7 -> "Ogni app aperta e verificata, una a una"
            else -> ""
        }

        // verifica della condizione di completamento
        val condizioneFatta = when (i) {
            1 -> true
            2 -> s.accessoFatto
            3 -> s.remoteInstallato && s.ponteRisponde
            4 -> s.altreAppTotali > 0 && s.altreAppInstallate >= s.altreAppTotali
            5 -> false               // nessun segnale in v1
            6 -> false               // nessun segnale in v1
            7 -> s.controlloFinaleFatto
            else -> false
        }

        // stato da assegnare
        val stato: StatoPasso
        var dettaglio = dettaglioBase

        if (!tuttiPrecedentiFatti) {
            // dopo il primo passo non completato: tutti DA_FARE
            stato = StatoPasso.DA_FARE
        } else {
            // è il passo "di turno"
            if (condizioneFatta) {
                stato = StatoPasso.FATTO
                // i precedenti rimangono tutti fatti, continuiamo
            } else {
                // non completato: stato specifico per il passo
                stato = when (i) {
                    2, 3, 4, 7 -> StatoPasso.IN_CORSO
                    5 -> StatoPasso.SERVE_TUO_TOCCO
                    6 -> StatoPasso.DA_FARE
                    else -> StatoPasso.IN_CORSO
                }
                // dopo questo passo tutti i successivi saranno DA_FARE
                tuttiPrecedentiFatti = false
            }

            // eventuali dettagli dinamici solo quando è il turno
            if (stato != StatoPasso.FATTO) {
                when (i) {
                    3 -> {
                        dettaglio = if (!s.remoteInstallato) {
                            "Da installare dal manifesto"
                        } else {
                            "Installato, ma il ponte non risponde"
                        }
                    }
                    4 -> {
                        if (s.altreAppTotali > 0 && s.altreAppInstallate < s.altreAppTotali) {
                            dettaglio = "Installate ${s.altreAppInstallate} di ${s.altreAppTotali}"
                        }
                    }
                }
            }
        }

        lista.add(PassoBootstrap(i, titolo, dettaglio, stato))
    }

    return lista
}

    /**
     * Restituisce una sintesi del numero di passi completati.
     */
    fun sintesi(passi: List<PassoBootstrap>): String {
    val fatti = passi.count { it.stato == StatoPasso.FATTO }
    return "$fatti passi fatti su 7"
}

    /**
     * Indica se la schermata "Mondo riacceso" puo essere mostrata.
     * Vero quando i passi 1,2,3,4,7 sono tutti FATTO (5 e 6 possono
     * restare in qualsiasi stato).
     */
    fun mondoRiacceso(passi: List<PassoBootstrap>): Boolean {
    val numeriDaControllare = setOf(1, 2, 3, 4, 7)
    return passi.filter { it.numero in numeriDaControllare }
        .all { it.stato == StatoPasso.FATTO }
}
}

package it.evoluzione.evo4.evoluzione

/** Modulo «Evoluzione» lato dati: registro delle fonti future (nessuna UI in questo lotto).
 * FITBIT_SERVER resta solo come voce legacy per il pacchetto data/fitbit
 * (API Fitbit spenta il 2026-11-02): NON e' nel catalogo Evoluzione dal
 * passo 239, sostituita da GOOGLE_HEALTH. */
enum class DataSource(val label: String) {
    HEALTH_CONNECT("Health Connect"),
    ZEPP_BILANCIA("Zepp (bilancia)"),
    GOOGLE_HEALTH("Google Health lato server"),
    FITBIT_SERVER("Fitbit diretto lato server (legacy)"),
}

data class SourceStatus(val source: DataSource, val connected: Boolean = false)

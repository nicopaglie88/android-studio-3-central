package it.evoluzione.evo4.evoluzione

/** Modulo «Evoluzione» lato dati: registro delle fonti future (nessuna UI in questo lotto). */
enum class DataSource(val label: String) {
    HEALTH_CONNECT("Health Connect"),
    ZEPP_BILANCIA("Zepp (bilancia)"),
    FITBIT_SERVER("Fitbit diretto lato server"),
}

data class SourceStatus(val source: DataSource, val connected: Boolean = false)

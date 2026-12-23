package it.evoluzione.evo4.ui.aggiornamenti

/**
 * Logica pura della sezione «Aggiornamenti» (SPEC-HOME §2.8, voce Altro).
 * Stato onesto: mostra SOLO la versione realmente installata (letta dal
 * PackageManager in MainActivity e passata qui). Il canale di controllo
 * aggiornamenti (OTA / store) NON e' ancora collegato: nessun controllo
 * finto, nessun «sei aggiornato» inventato — lo stato dice esplicitamente
 * che il controllo non e' disponibile e che la versione mostrata e' quella
 * installata. Quando il canale sara' collegato, [UpdateCheck] portera'
 * l'esito reale (dati nuovi / nessuna novita' / errore, con ora).
 */
enum class UpdateCheck { NOT_CONNECTED }

data class AggiornamentiUiState(
    val versionLabel: String,
    val check: UpdateCheck,
    val statusText: String,
    val noteText: String,
)

/**
 * @param versionName versionName del pacchetto installato; null/vuoto = non leggibile
 * @param versionCode versionCode del pacchetto installato; <=0 = non leggibile
 */
fun buildAggiornamenti(versionName: String?, versionCode: Long, releaseLabel: String? = null): AggiornamentiUiState {
    val name = versionName?.trim().orEmpty()
    // Passo 389: la release reale (es. «EVO4-703», da BuildConfig.RELEASE_LABEL
    // alimentato dal numero di run CI) sta in testa, cosi' Nicola distingue le
    // build a vista; senza etichetta di release resta il comportamento storico.
    val release = releaseLabel?.trim().orEmpty()
    val versionLabel = when {
        release.isNotEmpty() && name.isNotEmpty() && versionCode > 0 -> "Release installata: $release · versione $name (build $versionCode)"
        release.isNotEmpty() -> "Release installata: $release"
        name.isNotEmpty() && versionCode > 0 -> "Versione installata: $name (build $versionCode)"
        name.isNotEmpty() -> "Versione installata: $name"
        versionCode > 0 -> "Versione installata: build $versionCode (nome versione non leggibile)"
        else -> "Versione installata non leggibile su questo dispositivo"
    }
    return AggiornamentiUiState(
        versionLabel = versionLabel,
        check = UpdateCheck.NOT_CONNECTED,
        statusText = "Controllo aggiornamenti non ancora collegato",
        noteText = "Nessun aggiornamento viene scaricato o segnalato finché il canale " +
            "di distribuzione non è attivo: la versione qui sopra è quella realmente " +
            "installata, non un esito di controllo.",
    )
}

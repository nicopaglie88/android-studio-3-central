import it.evoluzione.evo4.ui.aggiornamenti.*

/**
 * Verifica host sezione Aggiornamenti: versione installata reale formattata,
 * stato controllo onesto NOT_CONNECTED (mai «sei aggiornato» finto),
 * versioni non leggibili dichiarate, mai inventate.
 */
fun main() {
    val real = buildAggiornamenti(versionName = "0.1.0", versionCode = 1)
    check(real.versionLabel == "Versione installata: 0.1.0 (build 1)") { "label reale: ${real.versionLabel}" }
    check(real.check == UpdateCheck.NOT_CONNECTED) { "check onesto: ${real.check}" }
    check(real.statusText.contains("non ancora collegato")) { "stato: ${real.statusText}" }
    check(!real.statusText.contains("aggiornato", ignoreCase = true) || real.statusText.contains("non ancora")) {
        "mai 'sei aggiornato' finto: ${real.statusText}"
    }
    check(real.noteText.contains("realmente")) { "nota onesta: ${real.noteText}" }

    val nameOnly = buildAggiornamenti(versionName = " 0.2.0 ", versionCode = 0)
    check(nameOnly.versionLabel == "Versione installata: 0.2.0") { "solo nome (trim): ${nameOnly.versionLabel}" }

    val codeOnly = buildAggiornamenti(versionName = null, versionCode = 7)
    check(codeOnly.versionLabel.contains("build 7") && codeOnly.versionLabel.contains("non leggibile")) {
        "solo build: ${codeOnly.versionLabel}"
    }

    val unreadable = buildAggiornamenti(versionName = " ", versionCode = -3)
    check(unreadable.versionLabel.contains("non leggibile")) { "illeggibile dichiarato: ${unreadable.versionLabel}" }
    check(unreadable.check == UpdateCheck.NOT_CONNECTED) { "illeggibile resta NOT_CONNECTED" }

    println("AggiornamentiCheck OK: versione reale 0.1.0 (build 1), controllo NOT_CONNECTED onesto senza 'sei aggiornato' finto, solo-nome/solo-build gestiti, versione illeggibile dichiarata mai inventata")
}

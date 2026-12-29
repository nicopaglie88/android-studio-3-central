import it.evoluzione.evo4.ui.seduta.ExerciseBlock
import it.evoluzione.evo4.ui.seduta.GymSessionLogic

/**
 * Lotto 926 (A7/T6-41, dossier unico) — test di regressione scritto
 * PRIMA della correzione. Sul campo (1118, foto 20/21): nelle righe
 * «A SEGUIRE» con nomi lunghi il target era troncato a destra
 * («pausa 1!» per «pausa 150s»): la Row dava spazio libero al nome e
 * misurava il target per ultimo, tagliandolo al bordo.
 * Regola A7: il testo target delle righe A SEGUIRE viene dalla sede
 * unica GymSessionLogic.upcomingTargetText ed e' SEMPRE completo;
 * nella schermata e' il nome a cedere spazio (weight + ellissi).
 */
private fun block(targetText: String?, progressText: String = "1/3 serie"): ExerciseBlock =
    ExerciseBlock(
        position = 2,
        name = "Distensioni con manubri su panca inclinata",
        restText = "recupero 150s",
        progressText = progressText,
        volumeText = null,
        sets = emptyList(),
        targetText = targetText,
    )

fun main() {
    // Caso del campo: target completo, mai accorciato dalla sede.
    val full = GymSessionLogic.upcomingTargetText(block("Target 3 × 8-12 · pausa 150s"))
    check(full == "3 × 8-12 · pausa 150s") { "target A SEGUIRE incompleto: '$full'" }
    check(full.endsWith("pausa 150s")) { "coda del target persa: '$full'" }

    // Senza target dichiarato: ripiego onesto sul progresso, invariato.
    val fallback = GymSessionLogic.upcomingTargetText(block(null, "2/4 serie"))
    check(fallback == "2/4 serie") { "ripiego progressText alterato: '$fallback'" }

    // Il formato sorgente del target (riga Target dell'esercizio
    // corrente) resta quello del lotto 608.
    val src = GymSessionLogic.targetText(3, "8-12", 150)
    check(src == "Target 3 × 8-12 · pausa 150s") { "formato targetText cambiato: '$src'" }
    val srcNoRest = GymSessionLogic.targetText(4, null, null)
    check(srcNoRest == "Target 4 × —") { "formato targetText senza pausa/reps cambiato: '$srcNoRest'" }

    println("TargetASeguire926Check OK")
}

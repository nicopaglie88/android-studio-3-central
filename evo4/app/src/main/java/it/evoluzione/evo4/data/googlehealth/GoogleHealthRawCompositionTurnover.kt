package it.evoluzione.evo4.data.googlehealth

/**
 * Ricambio di composizione della copertura grezzi tra giorni
 * consecutivi (passo 268, logica pura): per ogni coppia di
 * giorni consecutivi della finestra, la composizione (insieme
 * dei tipi presenti) e' identica, parzialmente diversa o
 * totalmente diversa (nessun tipo in comune, con almeno un
 * tipo presente in uno dei due giorni); giorno con piu' tipi
 * nuovi rispetto al giorno precedente (a parita' vince il
 * piu' recente, con data dichiarata).
 *
 * Base = copertura per giorno (passo 256). Diverso dalla
 * variazione giorno-giorno (passo 264, conteggi e salti di
 * numero): qui conta QUALI tipi compongono la giornata, non
 * quanti sono.
 *
 * Onesta':
 * - ricambio della composizione dei record elaborati, mai
 *   dei valori ne' giudizio sulla fonte: una composizione
 *   diversa non e' un'anomalia;
 * - due giorni entrambi vuoti contano come composizione
 *   identica (stesso insieme vuoto), dichiarati nella regola;
 * - meno di 2 date valide = null.
 */
data class GoogleHealthRawCompositionTurnover(
    val identicalPairs: Int,
    val partialPairs: Int,
    val disjointPairs: Int,
    val totalPairs: Int,
    val maxNewTypes: Int,
    val maxNewTypesDate: String?,
)

object GoogleHealthRawCompositionTurnoverLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawCompositionTurnover? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.size < 2) return null
        var identical = 0
        var partial = 0
        var disjoint = 0
        var maxNew = -1
        var maxNewDate: String? = null
        for (i in 1 until entries.size) {
            val prev = entries[i - 1].presentTypes.toSet()
            val curr = entries[i].presentTypes.toSet()
            when {
                prev == curr -> identical++
                prev.intersect(curr).isEmpty() -> disjoint++
                else -> partial++
            }
            val newTypes = (curr - prev).size
            if (newTypes >= maxNew) {
                maxNew = newTypes
                maxNewDate = entries[i].date
            }
        }
        return GoogleHealthRawCompositionTurnover(
            identicalPairs = identical,
            partialPairs = partial,
            disjointPairs = disjoint,
            totalPairs = entries.size - 1,
            maxNewTypes = if (maxNew < 0) 0 else maxNew,
            maxNewTypesDate = maxNewDate,
        )
    }

    fun turnoverText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("ricambio composizione copertura grezzi:")
            append(" su ${s.totalPairs} coppie di giorni consecutivi, identiche ${s.identicalPairs}, parzialmente diverse ${s.partialPairs}, senza tipi in comune ${s.disjointPairs}")
            append("; giorno con piu' tipi nuovi rispetto al precedente: ${s.maxNewTypes} il ${s.maxNewTypesDate}")
            append(" (composizione dei tipi presenti nei record elaborati, non valori ne' giudizio sulla fonte; due giorni vuoti contano identici)")
        }
    }
}

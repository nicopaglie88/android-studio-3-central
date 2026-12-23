package it.evoluzione.evo4.ui.theme

/**
 * Politica anti-spezzatura parole (correzione da collaudo Nicola
 * 2026-12-23 17:40: «parole spezzate a meta' riga»).
 * Causa radice: la tipografia del tema non dichiarava alcuna
 * strategia di a-capo, quindi il motore testi poteva spezzare le
 * parole lunghe a meta'. Politica unica per tutta l'app, applicata
 * in EvoTheme a OGNI stile della Typography:
 * - a-capo per paragrafo intero (le parole restano intere: una
 *   parola piu' lunga della riga va a capo intera, mai spezzata);
 * - sillabazione DISATTIVATA (nessun trattino di spezzatura).
 * Costanti pure dichiarate qui e verificate su host; EvoTheme le
 * applica con LineBreak.Paragraph (strategia paragrafo: qualita'
 * alta, sillabazione disattivata per definizione della strategia).
 */
object TextWrapPolicy {
    const val LINE_BREAK_STRATEGY = "PARAGRAPH"
    const val HYPHENATION = "NONE"
    const val WORDS_NEVER_SPLIT = true
}

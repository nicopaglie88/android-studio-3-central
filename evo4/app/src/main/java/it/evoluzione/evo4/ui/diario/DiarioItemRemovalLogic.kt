package it.evoluzione.evo4.ui.diario

/**
 * Lotto 987: sede propria delle funzioni del lotto 984, spostate da
 * DiarioLogic.kt (spostamento puro, corpi invariati) — il lotto 984
 * aveva portato DiarioLogic a 31 funzioni, oltre la soglia detekt
 * TooManyFunctions (30), con CI rossa su 984/985/986.
 */

/**
 * Lotto 984 (E101, fratello T6-35 metodo K): «Elimina voce» nel
 * dettaglio pasto — stessa classe distruttiva senza conferma del 917,
 * sulla singola voce. Stesso modello a due tap: chiave voce
 * «mealType:index»; il primo tap ARMA solo quella voce, il secondo
 * sulla stessa esegue; altra voce ri-arma e non esegue nulla.
 */
fun itemRemovalAction(armedItemKey: String?, tappedItemKey: String): MealRemovalAction =
    mealRemovalAction(armedItemKey, tappedItemKey, canRemove = true)

/** Etichetta onesta dell'azione sulla voce: la conferma si dichiara. */
fun itemRemovalLabel(armedItemKey: String?, tappedItemKey: String): String =
    if (armedItemKey == tappedItemKey) "Confermi? Tocca ancora per eliminare" else "Elimina voce"

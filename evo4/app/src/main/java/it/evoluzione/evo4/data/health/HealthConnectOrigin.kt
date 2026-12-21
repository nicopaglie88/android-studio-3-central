package it.evoluzione.evo4.data.health

/**
 * Origine reale dei record Health Connect (passo 235, logica pura): ogni
 * record HC porta nei metadati il pacchetto dell'app che lo ha scritto
 * (Metadata.dataOrigin.packageName). Da qui EVO distingue la FONTE VERA
 * dentro il canale Health Connect, invece di dichiarare tutto
 * «health_connect» in modo indistinto.
 *
 * Uso attuale: il peso. Nicola ha chiesto la bilancia Zepp come fonte
 * distinta e visibile: se il pacchetto di origine della pesata scelta e'
 * un'app Zepp, il record peso nasce con source «zepp» (la stessa source
 * che HomeAssembler sa gia' etichettare «Zepp»); altrimenti resta
 * «health_connect». Mai il contrario: senza origine nota NON si attribuisce
 * Zepp a sensazione.
 *
 * Pacchetti Zepp noti (app ufficiali Huami/Zepp che scrivono in HC):
 * - com.huami.watch.hmwatchmanager = app «Zepp»;
 * - com.xiaomi.hm.health = app «Zepp Life» (ex Mi Fit).
 * Mi Fitness (com.xiaomi.wearable) e' Xiaomi, non Zepp: resta canale HC.
 */
object HealthConnectOrigin {
    const val SOURCE_ZEPP: String = "zepp"

    val ZEPP_PACKAGES: Set<String> = setOf(
        "com.huami.watch.hmwatchmanager",
        "com.xiaomi.hm.health",
    )

    /** True solo se il pacchetto di origine e' un'app Zepp nota. Null/vuoto = false. */
    fun isZepp(packageName: String?): Boolean =
        !packageName.isNullOrBlank() && packageName.trim() in ZEPP_PACKAGES

    /** Source del record peso in base all'origine reale: «zepp» o il canale HC. */
    fun weightSource(packageName: String?): String =
        if (isZepp(packageName)) SOURCE_ZEPP else HealthConnectMapping.SOURCE

    /** Etichetta leggibile dell'origine, per i riepiloghi onesti in Evoluzione. */
    fun labelFor(packageName: String?): String = when {
        packageName.isNullOrBlank() -> "origine non dichiarata da Health Connect"
        isZepp(packageName) -> "Zepp (via Health Connect)"
        else -> "Health Connect ($packageName)"
    }
}

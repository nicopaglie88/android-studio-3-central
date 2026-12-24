import it.evoluzione.evo4.ui.home.*
/** Passo 488: icone originali app nella riga «Aggiorna» — scelta icona/fallback, mai distintivi con lettera. */
fun main() {
    val specs = ChannelIconLogic.SPECS
    check(specs.size == 2) { "due canali" }
    check(specs[0].label == "Zepp" && specs[1].label == "Health") { "scritte canali invariate" }
    check(specs.all { it.iconSizeDp == 24 }) { "dimensione = vecchi distintivi (24dp)" }
    check(specs[0].candidatePackages.first() == "com.huami.watch.hmwatchmanager") { "pacchetto Zepp indicato da Nicola per primo" }
    check(specs[0].fallbackAssetName == "ic_channel_zepp" && specs[1].fallbackAssetName == "ic_channel_health") { "asset di ripiego per canale" }
    // App installata -> icona vera da PackageManager.
    val withZepp = setOf("com.huami.watch.hmwatchmanager")
    check(ChannelIconLogic.installedPackageFor(ChannelIconLogic.ZEPP_SPEC, withZepp) == "com.huami.watch.hmwatchmanager") { "Zepp installata trovata" }
    check(ChannelIconLogic.iconSourceFor(ChannelIconLogic.ZEPP_SPEC, withZepp) == ChannelIconSource.INSTALLED_APP) { "fonte = app installata" }
    // Ordine candidati: il primo installato in ordine di lista vince.
    val healthPkgs = setOf("com.google.android.apps.fitness", "com.fitbit.FitbitMobile")
    check(ChannelIconLogic.installedPackageFor(ChannelIconLogic.HEALTH_SPEC, healthPkgs) == "com.fitbit.FitbitMobile") { "primo candidato installato in ordine" }
    // Nessuna app installata -> asset incluso, MAI lettera.
    check(ChannelIconLogic.installedPackageFor(ChannelIconLogic.ZEPP_SPEC, emptySet()) == null) { "nessuna installata = null" }
    check(ChannelIconLogic.iconSourceFor(ChannelIconLogic.HEALTH_SPEC, emptySet()) == ChannelIconSource.BUNDLED_ASSET) { "fonte = asset incluso" }
    check(ChannelIconSource.values().none { it.name.contains("LETTER") }) { "nessuna fonte 'lettera' esiste" }
    println("ChannelIcons488Check OK")
}

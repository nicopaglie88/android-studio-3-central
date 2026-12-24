import it.evoluzione.evo4.data.health.HealthConnectManifestLogic
import java.io.File

/**
 * Check host lotto 492: le dichiarazioni di manifest richieste da Health
 * Connect (activity rationale + activity-alias VIEW_PERMISSION_USAGE)
 * sono presenti nel manifest reale dell'app, i frammenti richiesti sono
 * quelli della guida ufficiale e il testo rationale e' presente e breve.
 */
fun main() {
    check(HealthConnectManifestLogic.ACTION_SHOW_PERMISSIONS_RATIONALE ==
        "androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE") { "azione rationale errata" }
    check(HealthConnectManifestLogic.ACTION_VIEW_PERMISSION_USAGE ==
        "android.intent.action.VIEW_PERMISSION_USAGE") { "azione alias errata" }
    check(HealthConnectManifestLogic.CATEGORY_HEALTH_PERMISSIONS ==
        "android.intent.category.HEALTH_PERMISSIONS") { "categoria errata" }
    check(HealthConnectManifestLogic.PERMISSION_START_VIEW_PERMISSION_USAGE ==
        "android.permission.START_VIEW_PERMISSION_USAGE") { "permesso alias errato" }
    check(HealthConnectManifestLogic.requiredFragments().size == 6) { "frammenti richiesti != 6" }

    // Manifest reale dell'app: nessuna dichiarazione mancante.
    val manifest = File("app/src/main/AndroidManifest.xml").readText()
    val missing = HealthConnectManifestLogic.missingDeclarations(manifest)
    check(missing.isEmpty()) { "dichiarazioni mancanti nel manifest reale: $missing" }
    check(HealthConnectManifestLogic.isComplete(manifest)) { "manifest non completo" }

    // Un manifest senza le dichiarazioni del lotto 492 (forma pre-correzione)
    // deve risultare incompleto con tutti i frammenti dichiarati mancanti.
    val bare = "<manifest><application><activity android:name=\".MainActivity\"/></application></manifest>"
    check(HealthConnectManifestLogic.missingDeclarations(bare).size == 6) {
        "manifest vuoto: attesi 6 mancanti"
    }
    check(!HealthConnectManifestLogic.isComplete(bare)) { "manifest vuoto dato completo" }

    // Rimozione di un solo frammento = esattamente quel frammento mancante.
    val broken = manifest.replace(HealthConnectManifestLogic.CATEGORY_HEALTH_PERMISSIONS, "x")
    check(HealthConnectManifestLogic.missingDeclarations(broken) ==
        listOf(HealthConnectManifestLogic.CATEGORY_HEALTH_PERMISSIONS)) {
        "rimozione categoria non rilevata in modo esatto"
    }

    // Testo rationale: presente, dichiara la sola lettura, lunghezza contenuta.
    val text = HealthConnectManifestLogic.rationaleText()
    check(text.contains("sola lettura")) { "rationale senza sola lettura" }
    check(text.contains("Health Connect")) { "rationale senza fonte" }
    check(text.length in 100..600) { "rationale fuori misura: ${text.length}" }

    println("HealthConnectManifest492Check OK")
}

import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore

/** Passo 452 (fronte 1): avviso primario dentro il giro senza cancellazione silenziosa — custode che dichiara vince; custode muto + fascio calcolato = primario del fascio (anche null, assenza dichiarata); custode muto + fascio NON calcolato = il primario pre-giro resta, mai compagni senza primario. */
fun main() {
    val pre = "Avviso pre-giro (ripristinato all'apertura)"
    val holder = "Avviso del custode del giro"
    val bundle = "Avviso primario dal fascio (ripiego cross-slot)"
    // Custode che dichiara: vince sempre, con o senza fascio calcolato.
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeInRound(pre, holder, bundleComputed = false, bundlePrimary = null) == holder) { "custode dichiara, fascio saltato: vince il custode" }
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeInRound(pre, holder, bundleComputed = true, bundlePrimary = bundle) == holder) { "custode dichiara, fascio calcolato: vince il custode" }
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeInRound(null, holder, bundleComputed = false, bundlePrimary = null) == holder) { "custode dichiara senza pre-giro: vince il custode" }
    // Custode muto + fascio calcolato: vale il fascio.
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeInRound(pre, null, bundleComputed = true, bundlePrimary = bundle) == bundle) { "custode muto, fascio calcolato: ripiego del fascio" }
    // Custode muto + fascio calcolato con primario null: assenza dichiarata dal fascio sulle finestre del giro, il pre-giro NON resuscita.
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeInRound(pre, null, bundleComputed = true, bundlePrimary = null) == null) { "custode muto, fascio calcolato null: assenza dichiarata, niente resurrezione" }
    // Custode muto + fascio NON calcolato (guardia sui compagni gia' completi): il pre-giro RESTA — il difetto corretto dal passo 452.
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeInRound(pre, null, bundleComputed = false, bundlePrimary = null) == pre) { "custode muto, fascio saltato: il primario pre-giro resta" }
    // Il primario del fascio passato ma fascio non calcolato non deve mai essere usato.
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeInRound(pre, null, bundleComputed = false, bundlePrimary = bundle) == pre) { "fascio non calcolato: il suo primario non viene usato" }
    // Mai avvisi inventati: tutto null resta null in ogni combinazione.
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeInRound(null, null, bundleComputed = false, bundlePrimary = null) == null) { "tutto null (fascio saltato): null" }
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeInRound(null, null, bundleComputed = true, bundlePrimary = null) == null) { "tutto null (fascio calcolato): null" }
    println("RawResumeNoticePrimaryInRound452Check OK")
}

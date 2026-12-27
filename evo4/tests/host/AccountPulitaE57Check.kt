import it.evoluzione.evo4.data.remote.NeonAuthSession
import it.evoluzione.evo4.data.remote.authSessionStatusText
import it.evoluzione.evo4.data.remote.neonSessionStatusText
import it.evoluzione.evo4.ui.account.buildAccountAuthUiState
import it.evoluzione.evo4.ui.account.buildAccountState

/**
 * E57 (lotto 785, quadro C.8): gli stati di accesso non contengono il gergo
 * «Neon» e non ripetono l'email (sta una sola volta in testata, sessionText);
 * lo stato resta onesto e distinto per ramo.
 */
fun chkE57(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    val now = 1_800_000_000_000L
    val email = "nicola@example.it"
    val valid = NeonAuthSession("TOK", "REF", email, now + 3_600_000L)
    val expiredRefresh = NeonAuthSession("TOK", "REF", email, now - 1_000L)
    val expiredNoRefresh = NeonAuthSession("TOK", null, email, now - 1_000L)

    val texts = listOf(
        authSessionStatusText(null, now),
        authSessionStatusText(valid, now),
        authSessionStatusText(expiredRefresh, now),
        authSessionStatusText(expiredNoRefresh, now),
        neonSessionStatusText(null, now),
        neonSessionStatusText(valid, now),
        neonSessionStatusText(expiredRefresh, now),
        neonSessionStatusText(expiredNoRefresh, now),
        buildAccountAuthUiState(false, null, now).statusText,
        buildAccountAuthUiState(true, null, now, signingIn = true).statusText,
        buildAccountAuthUiState(true, valid, now).statusText,
    )
    texts.forEach { t ->
        chkE57(!t.contains("Neon"), "gergo Neon nello stato: $t")
        chkE57(!t.contains(email), "email ripetuta nello stato: $t")
        chkE57(!t.contains("TOK"), "token nello stato: $t")
    }
    chkE57(authSessionStatusText(valid, now).contains("sessione attiva"), "ramo attiva perso")
    chkE57(authSessionStatusText(expiredRefresh, now).contains("rinnovo"), "ramo rinnovo perso")
    chkE57(authSessionStatusText(expiredNoRefresh, now).contains("nuovo accesso"), "ramo nuovo accesso perso")
    chkE57(authSessionStatusText(null, now).contains("nessuna sessione"), "ramo nessuna sessione perso")

    // L'email resta visibile UNA volta: nella testata (sessionText).
    val header = buildAccountState(null, now, authEmail = email)
    chkE57(header.sessionText.contains(email), "email sparita dalla testata")
    chkE57(!header.statusText.contains(email), "email anche nello statusText testata")

    println("AccountPulitaE57Check OK: stati senza gergo e senza email ripetuta, testata con email")
}

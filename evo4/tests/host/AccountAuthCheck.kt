import it.evoluzione.evo4.data.remote.SupabaseAuthSession
import it.evoluzione.evo4.ui.account.buildAccountAuthUiState
import it.evoluzione.evo4.ui.account.validateSignInForm

fun chkA(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    val now = 1_800_000_000_000L
    chkA(validateSignInForm("non-email", "pw") != null, "email invalida accettata dal form")
    chkA(validateSignInForm("a@b.co", "") != null, "password vuota accettata dal form")
    chkA(validateSignInForm("a@b.co", "pw") == null, "form valido rifiutato")

    val noKey = buildAccountAuthUiState(false, null, now)
    chkA(!noKey.configured && !noKey.canSignIn && !noKey.hasValidSession, "senza chiave stato errato: $noKey")
    chkA(noKey.statusText.contains("non cablata"), "senza chiave non dichiarato: ${noKey.statusText}")

    val noSession = buildAccountAuthUiState(true, null, now)
    chkA(noSession.configured && noSession.canSignIn && !noSession.hasValidSession, "con chiave senza sessione: $noSession")
    chkA(noSession.statusText.contains("nessuna sessione"), "assenza non dichiarata: ${noSession.statusText}")

    val session = SupabaseAuthSession("TOK", "REF", "a@b.co", now + 3_600_000L)
    val active = buildAccountAuthUiState(true, session, now)
    chkA(active.hasValidSession && !active.canSignIn, "sessione valida: $active")
    chkA(active.statusText.contains("sessione attiva"), "attiva non dichiarata: ${active.statusText}")
    chkA(!active.statusText.contains("TOK"), "token nel testo!")

    val expired = buildAccountAuthUiState(true, session, now + 3_600_000L)
    chkA(!expired.hasValidSession && expired.canSignIn, "scaduta riapre il form: $expired")
    chkA(expired.statusText.contains("scaduta"), "scaduta non dichiarata: ${expired.statusText}")

    val busy = buildAccountAuthUiState(true, null, now, signingIn = true, message = "x")
    chkA(!busy.canSignIn && busy.signingIn && busy.message == "x", "in corso: $busy")

    println("AccountAuthCheck OK")
}

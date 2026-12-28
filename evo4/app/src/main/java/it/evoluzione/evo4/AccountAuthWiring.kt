package it.evoluzione.evo4

import android.content.Context
import it.evoluzione.evo4.ui.account.AccountViewModel
import it.evoluzione.evo4.ui.account.AuthSessionStore
import it.evoluzione.evo4.ui.account.SessionStore

/**
 * Lotto 794 (E30-a): cablaggio Account/auth estratto da
 * MainActivity a comportamento invariato: stesse
 * SharedPreferences cifrate e non, stessa sessione condivisa,
 * stesso SessionEnsurer e stessa chiamata di rinnovo
 * all'avvio (ensureSessionFresh dentro la fabbrica, prima del
 * cablaggio successivo come nell'inline).
 */

fun createAccountViewModel(
    context: Context,
    ghRawHolder: GhRawSessionHolder,
    repoHolder: RepositorySessionHolder,
    neonHolder: NeonSessionHolder,
): AccountViewModel {
    val accountPrefs = context.getSharedPreferences("evo4_account", Context.MODE_PRIVATE)
    val authPrefs = it.evoluzione.evo4.data.security.SecurePrefs.encrypted(context, "evo4_auth")
    // Lotto 490 (Neon): client Neon Auth (Better Auth) — sign-in
    // email, scambio JWT per la Data API, rinnovo dallo scambio
    // col token di sessione salvato. Sostituisce il client GoTrue
    // Supabase; store sessione e logica di rinnovo (passo 412)
    // invariati. Primo accesso di Nicola = un login in app (con
    // registrazione automatica se l'account Neon non esiste).
    val supabaseAuthClient = it.evoluzione.evo4.data.remote.NeonAuthHttpClient()
    // Passo 414: rinnovo per i giri grezzi — stesso client Auth
    // dell'Account; a rinnovo riuscito la sessione aggiornata
    // viene PERSISTITA nello store condiviso e il nuovo access
    // token torna al lettore, che ripete il giro una sola volta.
    ghRawHolder.refresher = { session ->
        when (val refreshed = supabaseAuthClient.refreshSession(session, System.currentTimeMillis())) {
            is it.evoluzione.evo4.data.remote.NeonSignInResult.Success -> {
                authPrefs.edit().putString("session",
                    it.evoluzione.evo4.data.remote.serializeAuthSession(refreshed.session)).apply()
                refreshed.session.accessToken
            }
            is it.evoluzione.evo4.data.remote.NeonSignInResult.Failure -> null
        }
    }
    // Lotto 514: ensurer dei percorsi autenticati — legge la
    // sessione salvata, la rinnova se scaduta (SessionEnsureLogic)
    // PRIMA di costruire la config, persiste la sessione
    // rinnovata nello store condiviso e svuota lo store solo
    // se il server ha rifiutato il rinnovo (revoca reale).
    // Lotto 558: l'implementazione e' la classe condivisa
    // SessionEnsurer (stessa semantica del 514), usata anche
    // dalla sorgente remota del repository e dal worker.
    val sessionEnsurer = it.evoluzione.evo4.data.remote.SessionEnsurer(
        readRaw = { authPrefs.getString("session", null) },
        writeRaw = { raw -> authPrefs.edit().putString("session", raw).apply() },
        clearRaw = { authPrefs.edit().remove("session").apply() },
        refreshFn = { session, now -> supabaseAuthClient.refreshSession(session, now) },
        apiKey = BuildConfig.SUPABASE_API_KEY,
    )
    repoHolder.ensurer = sessionEnsurer
    neonHolder.ensurer = {
        sessionEnsurer.ensuredConfig(System.currentTimeMillis())
    }
    val accountViewModel = AccountViewModel(object : SessionStore {
        override fun readRaw(): String? = accountPrefs.getString("session", null)
        override fun writeRaw(raw: String) {
            accountPrefs.edit().putString("session", raw).apply()
        }
    }, authStore = object : AuthSessionStore {
        override fun readRaw(): String? = authPrefs.getString("session", null)
        override fun writeRaw(raw: String) {
            authPrefs.edit().putString("session", raw).apply()
        }
    }, apiKeyPresent = true, // Lotto 490: endpoint Neon Auth pubblico cablato in build, accesso sempre tentabile.
        signInFn = { email, password, now -> supabaseAuthClient.signIn(email, password, now) },
        refreshFn = { session, now -> supabaseAuthClient.refreshSession(session, now) },
        // Lotto 839 (E79): rinnovo della delega «Collega chat pasti»
        // a ogni login riuscito — la sessione scade e senza rinnovo
        // la chat vede «in_attesa/delega_scaduta». Gira in un thread
        // dedicato (chiamata HTTP bloccante), esito non bloccante:
        // il tasto manuale in Evoluzione resta la via dichiarata.
        onSignInSuccess = { session ->
            kotlin.concurrent.thread(isDaemon = true, name = "evo-delega-pasti") {
                runCatching {
                    it.evoluzione.evo4.data.remote.MealDelegateHttpClient({
                        val token = session.refreshToken
                        if (session.accessToken.isBlank() || token.isNullOrBlank()) null
                        else it.evoluzione.evo4.data.remote.MealDelegateCredentials(session.accessToken, token)
                    }).delegate()
                }
            }
        })
    // Passo 412: rinnovo automatico all'avvio — una sessione salvata
    // scaduta col refresh token viene rinnovata qui, senza aspettare
    // l'apertura della pagina Account, cosi' anche i giri grezzi in
    // Evoluzione (che leggono la sessione salvata a ogni giro)
    // trovano il token rinnovato persistito.
    accountViewModel.ensureSessionFresh()
    return accountViewModel
}

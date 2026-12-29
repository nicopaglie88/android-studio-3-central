package it.yoghi.remote

import android.app.Activity
import android.app.KeyguardManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager

/**
 * Attivita' trasparente del comando wake (Remote 3.0): accende lo schermo
 * con setTurnScreenOn e puo' stare sopra la schermata di blocco
 * (setShowWhenLocked). Non sblocca nulla da sola: con extra "dismiss=true"
 * chiede al sistema di chiudere il keyguard, cosa che Android concede solo
 * se il blocco non e' sicuro o il dispositivo e' in stato fidato; con un
 * blocco sicuro il sistema mostra la sua schermata di autenticazione.
 * Si chiude da sola dopo ~1,5 s.
 */
class WakeActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTurnScreenOn(true)
        setShowWhenLocked(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (intent?.getBooleanExtra(EXTRA_DISMISS_KEYGUARD, false) == true) {
            try {
                getSystemService(KeyguardManager::class.java)
                    .requestDismissKeyguard(this, null)
            } catch (t: Throwable) {
                // sistema che rifiuta: lo sblocco resta all'utente o alla sonda PIN
            }
        }
        Handler(Looper.getMainLooper()).postDelayed({ finish() }, 1500)
    }

    companion object {
        const val EXTRA_DISMISS_KEYGUARD = "dismiss_keyguard"
    }
}

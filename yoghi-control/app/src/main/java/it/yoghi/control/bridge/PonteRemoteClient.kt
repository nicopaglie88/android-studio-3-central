package it.yoghi.control.bridge

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import it.yoghi.remote.IRemoteBridge
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

// L3 · Client del ponte locale YOGHI -> Remote (contratto 3.36, SPECIFICHE §4).
// Bind esplicito al servizio di Remote; allowlist certificati lato Remote.
// Ponte assente (Remote non installato / bind rifiutato) = stato distinto,
// mai eccezione in UI: il chiamante dichiara «ponte non disponibile» e offre
// solo il ripiego di sistema su tap esplicito (SPECIFICHE §2).
// Nessun permesso di installazione qui: scarica e installa Remote.

class PonteRemoteClient(private val context: Context) {

    private var bridge: IRemoteBridge? = null
    private var connection: ServiceConnection? = null

    /** true se il bind riesce entro il giro di chiamata; false = ponte assente. */
    suspend fun connetti(): Boolean {
        bridge?.let { return true }
        val intent = Intent(ACTION_BIND).setPackage(REMOTE_PACKAGE)
        return suspendCancellableCoroutine { cont ->
            val conn = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                    bridge = IRemoteBridge.Stub.asInterface(service)
                    if (cont.isActive) cont.resume(bridge != null)
                }

                override fun onServiceDisconnected(name: ComponentName?) {
                    bridge = null
                }
            }
            connection = conn
            val avviato = runCatching { context.bindService(intent, conn, Context.BIND_AUTO_CREATE) }
                .getOrDefault(false)
            if (!avviato && cont.isActive) cont.resume(false)
            cont.invokeOnCancellation { chiudi() }
        }
    }

    /** INSTALL sincrona sul binder: STARTED | BUSY | INVALID | null (ponte assente). */
    fun install(
        url: String,
        sha256: String,
        expectPackage: String,
        expectVersionCode: Long,
        requestId: String,
    ): String? = runCatching {
        bridge?.install(url, sha256, expectPackage, expectVersionCode.toInt(), requestId)
    }.getOrNull()

    fun installStatus(): String? = runCatching { bridge?.installStatus() }.getOrNull()

    fun remoteState(): String? = runCatching { bridge?.remoteState() }.getOrNull()

    /** Sblocco sviluppatore: registra la richiesta. PENDING | INVALID | null
     *  (ponte assente o Remote senza il metodo, pre-3.47: via non disponibile). */
    fun requestDevUnlock(requestId: String): String? =
        runCatching { bridge?.requestDevUnlock(requestId) }.getOrNull()

    /** Stato concessione (JSON del contratto); la lettura GRANTED consuma. */
    fun devUnlockStatus(requestId: String): String? =
        runCatching { bridge?.devUnlockStatus(requestId) }.getOrNull()

    fun chiudi() {
        connection?.let { runCatching { context.unbindService(it) } }
        connection = null
        bridge = null
    }

    companion object {
        const val REMOTE_PACKAGE = "it.yoghi.remote"
        const val ACTION_BIND = "it.yoghi.remote.action.BIND_BRIDGE"
    }
}

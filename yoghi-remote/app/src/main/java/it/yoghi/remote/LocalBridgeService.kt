package it.yoghi.remote

import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * L-EXT4 (Remote 3.25) — canale locale tra Yoghi Remote e l'app
 * YOGHI (it.yoghi.control): YOGHI chiede a Remote di installare un
 * APK con la sua sessione PackageInstaller (proprieta' degli
 * aggiornamenti), ne legge l'esito e legge lo stato del servizio.
 *
 * Il servizio e' esportato perche' un'altra app possa collegarsi,
 * ma OGNI chiamata verifica il certificato di firma del chiamante
 * Rotazione chiave 2026-12-30: certificato proprio aggiornato alla
 * chiave nuova (3.34); il certificato della chiave compromessa e' uscito
 * dalla allowlist.
 * (dall'uid Binder) contro una allowlist: il certificato dedicato
 * di YOGHI e, per l'autoprova sul campo, quello di Remote stessa.
 * Un chiamante fuori allowlist riceve SecurityException su ogni
 * metodo. Il segreto del relay NON passa da questo canale.
 */
class LocalBridgeService : Service() {

    companion object {
        const val ACTION_BIND = "it.yoghi.remote.action.BIND_BRIDGE"

        private val ALLOWED_CERT_SHA256 = setOf(
            // YOGHI — it.yoghi.control (chiave dedicata, consegna D2 di Yoghi Control)
            "4d3b7b27783f4158a61156ef3dc1a90cb1c6fa8fa6b12c2296edbe06a321a180",
            // Yoghi Remote stessa (autoprova bridge_selftest)
            "5993b0d2fb04f6beec90e7015df2e28e6d9c491b094be1848072a760114fa76b"
        )
    }

    private val installBusy = AtomicBoolean(false)
    private val installWorker = Executors.newSingleThreadExecutor()

    private fun callerCertSha256(): String? {
        val uid = Binder.getCallingUid()
        val pkgs = packageManager.getPackagesForUid(uid) ?: return null
        for (pkg in pkgs) {
            try {
                val signers = if (Build.VERSION.SDK_INT >= 28) {
                    val info = packageManager.getPackageInfo(
                        pkg, PackageManager.GET_SIGNING_CERTIFICATES
                    )
                    info.signingInfo?.apkContentsSigners
                } else {
                    @Suppress("DEPRECATION")
                    packageManager.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures
                } ?: continue
                for (sig in signers) {
                    val digest = MessageDigest.getInstance("SHA-256")
                        .digest(sig.toByteArray())
                    return digest.joinToString("") { "%02x".format(it) }
                }
            } catch (t: Throwable) {
                // prova il prossimo pacchetto dell'uid
            }
        }
        return null
    }

    private fun checkCaller() {
        val cert = callerCertSha256()
        if (cert == null || cert !in ALLOWED_CERT_SHA256) {
            throw SecurityException(
                "chiamante non autorizzato: certificato non in allowlist"
            )
        }
    }

    private val binder = object : IRemoteBridge.Stub() {
        override fun install(
            url: String,
            expectPackage: String,
            expectVersionCode: Int
        ): String {
            checkCaller()
            if (!installBusy.compareAndSet(false, true)) return "BUSY"
            val p = JSONObject()
            p.put("url", url)
            if (expectPackage.isNotEmpty()) p.put("expect_package", expectPackage)
            if (expectVersionCode > 0) p.put("expect_version_code", expectVersionCode)
            installWorker.execute {
                try {
                    PollService.runInstall(this@LocalBridgeService, p)
                } catch (t: Throwable) {
                    // l'esito vive in InstallBridge.lastResult e in scatola nera
                } finally {
                    installBusy.set(false)
                }
            }
            return "STARTED"
        }

        override fun installStatus(): String {
            checkCaller()
            val o = JSONObject()
            o.put("last_result", InstallBridge.lastResult)
            o.put("pending_user_action", InstallBridge.pendingUserAction)
            o.put("busy", installBusy.get())
            return o.toString()
        }

        override fun remoteState(): String {
            checkCaller()
            val svc = PollService.instance
                ?: return "{\"error\":\"poll service not running\"}"
            return svc.statusJson().toString()
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder
}

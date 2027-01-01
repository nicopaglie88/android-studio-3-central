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
 *
 * Remote 3.36 (contratto via A con Yoghi Control): install richiede
 * anche lo SHA-256 atteso (obbligatorio) e un requestId; la
 * verifica dell'impronta avviene in PollService.runInstall, unico
 * percorso condiviso col comando relay install_apk.
 *
 * Remote 3.47 (DISEGNO-SBLOCCO-SVILUPPATORE-PONTE): il ponte
 * espone anche requestDevUnlock/devUnlockStatus per lo sblocco
 * della sezione sviluppatore di YOGHI «tramite Yoghi» — SOLO
 * richiesta e stato: nessun metodo di concessione o revoca, la
 * decisione arriva solo dal canale operatore. Stato in Prefs.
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
            sha256: String,
            expectPackage: String,
            expectVersionCode: Int,
            requestId: String
        ): String {
            checkCaller()
            // Remote 3.36 (contratto via A): lo SHA-256 atteso e'
            // obbligatorio sul ponte — senza impronta dichiarata la
            // richiesta e' INVALID e non parte nulla (il controllo
            // precede BUSY: una richiesta malformata non occupa).
            if (sha256.isEmpty()) return "INVALID"
            if (!installBusy.compareAndSet(false, true)) return "BUSY"
            val effectiveRequestId = if (requestId.isNotEmpty()) {
                requestId
            } else {
                java.util.UUID.randomUUID().toString()
            }
            InstallBridge.beginRequest(effectiveRequestId, sha256)
            val p = JSONObject()
            p.put("url", url)
            p.put("sha256", sha256)
            p.put("request_id", effectiveRequestId)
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
            // Remote 3.43 (SPEC-343-SHA-EFFETTIVO): ripiego sui
            // valori persistiti in Prefs quando le volatili sono
            // vuote (processo ricreato dopo il tentativo): l'ultimo
            // contesto di installazione resta leggibile invece di
            // tornare stringhe vuote.
            o.put(
                "request_id",
                InstallBridge.currentRequestId.ifEmpty {
                    Prefs.lastInstallRequestId(this@LocalBridgeService)
                }
            )
            o.put(
                "sha256_expected",
                InstallBridge.sha256Expected.ifEmpty {
                    Prefs.lastInstallShaExpected(this@LocalBridgeService)
                }
            )
            o.put(
                "sha256_actual",
                InstallBridge.sha256Actual.ifEmpty {
                    Prefs.lastInstallShaActual(this@LocalBridgeService)
                }
            )
            return o.toString()
        }

        override fun remoteState(): String {
            checkCaller()
            val svc = PollService.instance
                ?: return "{\"error\":\"poll service not running\"}"
            return svc.statusJson().toString()
        }

        override fun requestDevUnlock(requestId: String): String {
            checkCaller()
            // Remote 3.47 (DISEGNO-SBLOCCO-SVILUPPATORE-PONTE):
            // lato richiesta dello sblocco sviluppatore — l'app
            // registra la sua richiesta, la concessione NON passa
            // da qui (solo canale operatore, comando relay
            // dev_unlock_grant): l'app non puo' concedersi lo
            // sblocco da sola. Stato e lock condivisi in Prefs.
            if (requestId.isNullOrEmpty()) return "INVALID"
            Prefs.devUnlockRequest(this@LocalBridgeService, requestId)
            return "PENDING"
        }

        override fun devUnlockStatus(requestId: String): String {
            checkCaller()
            // Remote 3.47: lettura di stato dello sblocco
            // sviluppatore — la lettura che restituisce GRANTED
            // consuma la concessione in modo atomico (Prefs,
            // lock condiviso col dispatcher operatore): una
            // seconda lettura da' UNKNOWN.
            return Prefs.devUnlockStatusJson(this@LocalBridgeService, requestId)
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder
}

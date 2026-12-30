package it.yoghi.remote;

// L-EXT4 (Remote 3.25): contratto del canale locale Remote <-> YOGHI.
// Azioni: INSTALL (avvia, risponde subito STARTED/BUSY/INVALID),
// INSTALL_STATUS (esito e attesa utente, JSON), REMOTE_STATE
// (stato del servizio Remote, stesso JSON di status2).
// Ogni chiamata verifica il certificato di firma del chiamante
// contro la allowlist nel servizio: altri chiamanti ricevono
// SecurityException.
//
// Remote 3.36 (contratto via A con Yoghi Control): install porta
// anche lo SHA-256 atteso dell'APK — OBBLIGATORIO, vuoto = INVALID —
// e un requestId di correlazione scelto dal chiamante. Remote
// verifica l'impronta del file scaricato PRIMA di aprire qualsiasi
// sessione PackageInstaller: a mismatch l'esito e' SHA_MISMATCH e
// nessuna sessione si apre. installStatus espone request_id,
// sha256_expected e sha256_actual accanto ai campi vigenti
// (last_result, pending_user_action, busy).
interface IRemoteBridge {
    String install(String url, String sha256, String expectPackage, int expectVersionCode, String requestId);
    String installStatus();
    String remoteState();
}

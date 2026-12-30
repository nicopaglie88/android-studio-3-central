package it.yoghi.remote;

// L-EXT4 (Remote 3.25): contratto del canale locale Remote <-> YOGHI.
// Azioni: INSTALL (avvia, risponde subito STARTED/BUSY),
// INSTALL_STATUS (esito e attesa utente, JSON), REMOTE_STATE
// (stato del servizio Remote, stesso JSON di status2).
// Ogni chiamata verifica il certificato di firma del chiamante
// contro la allowlist nel servizio: altri chiamanti ricevono
// SecurityException.
interface IRemoteBridge {
    String install(String url, String expectPackage, int expectVersionCode);
    String installStatus();
    String remoteState();
}

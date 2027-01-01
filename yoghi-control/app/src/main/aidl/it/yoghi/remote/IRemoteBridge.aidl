package it.yoghi.remote;

// L3 · Contratto ponte Remote 3.36/vc38 (ritorno chat Remote, 2026-12-30 21:53,
// via (A) ESTENSIONE — sostituisce la firma 3.25 a 3 argomenti, che sparisce).
// install: sha256 OBBLIGATORIO (vuoto -> INVALID); requestId vuoto -> lo genera
// Remote e lo riporta in installStatus. Verifica sha256 lato Remote dopo lo
// scarico e PRIMA di qualsiasi sessione PackageInstaller.
interface IRemoteBridge {
    String install(String url, String sha256, String expectPackage,
                   int expectVersionCode, String requestId);
    String installStatus();
    String remoteState();
    // Control 2.0 Tappa 2 · Sblocco sviluppatore via ponte (contratto chat 98,
    // DISEGNO-SBLOCCO-SVILUPPATORE-PONTE.md): l'app registra la richiesta;
    // la concessione nasce SOLO dal canale operatore (nessun metodo di
    // concessione lato app). La lettura GRANTED consuma in modo atomico.
    String requestDevUnlock(String requestId);
    String devUnlockStatus(String requestId);
}

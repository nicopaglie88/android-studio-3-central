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
}

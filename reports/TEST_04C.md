# TEST 04C — Collaudo bidirezionale Chat/Codex

- Modalità L3: Codex desktop, attestato dalla sessione operativa e dall'esecuzione nel terminale PowerShell locale.
- Fonti GitHub: Issue #4, `AGENTS.md`, `PROTOCOLLO_OPERATIVO_CENTRALE.md` (3.0), `PROJECT_STATE.md` e `STUDIO_STATE.md`.
- Branch `test04c/handoff-codex`; base verificata `8f3161a1e3beed90f4efbaa1224630f883a07575`. Issue aperta e PRONTO senza commenti prima della presa in carico.
- Soli file aggiunti: `collaudi/test04c/Clamp.kt`, `collaudi/test04c/ClampTest.kt`, `reports/TEST_04C.md`.
- Toolchain già presente: `kotlinc -version` → kotlinc-jvm 2.4.0 (exit 0); `java -version` → OpenJDK 25.0.4, build 25.0.4+-16339643-b508.27 (exit 0).
- `kotlinc collaudi/test04c/Clamp.kt collaudi/test04c/ClampTest.kt -include-runtime -d <jar-temporaneo>` → exit 0, nessun output.
- `java -jar <jar-temporaneo>` → exit 0, output `PASS: 7/7 clampPercent checks`. JAR fuori dal repository, poi rimosso.
- Revisione dei casi: −1 e Int.MIN_VALUE → 0; 0, 42 e 100 invariati; 101 e Int.MAX_VALUE → 100. Diff limitato ai tre file e `git diff --cached --check` superato.
- Limite di trasporto: Git HTTPS privo di credenziali nel terminale. Verifica locale in area isolata e pubblicazione via connettore GitHub sul solo branch assegnato.

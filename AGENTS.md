# AGENTS.md — Android Autonomous Software Studio 3.0 / STUDIO-3.0-H24-r2

## Scope and workflow
Apply to this repository. Bootstrap from https://github.com/nicopaglie88/android-studio-3-central (main): FONTI.md, STUDIO_INDEX.md, H24_INTERFACCIA.md and H24_UNIVERSALE.md. Resolve the assigned app and issue; local sessions must explicitly verify these sources. Read `PROTOCOLLO_OPERATIVO_CENTRALE.md`, `PROJECT_STATE.md`, the assigned GitHub issue (or `SESSION_HANDOFF.md` fallback), and relevant local instructions. Respect repository-specific rules and the authorized task. Do not assume access to ChatGPT conversations. If a necessary file or permission is missing, report it and finish independent work.

- Verify repository, branch, base SHA, working tree and assigned issue before edits. Preserve unrelated changes. Use a task branch and incremental checkpoints; do not force-push, destructively reset, or merge without authorization.
- Implement the requested scope and acceptance criteria; avoid speculative refactors. Follow existing architecture, design system, Kotlin/Java and Gradle conventions. Inspect actual modules, variants, wrapper, JDK and SDK before choosing commands.
- Protect secrets, signing keys and personal data. Never print or commit them. No unauthorized spending, publishing, destructive operations, or privileged execution of untrusted code.
- Prefer existing CI results for the same SHA/configuration. For native Gradle projects, typical checks are `./gradlew :app:lintDebug :app:testDebugUnitTest :app:assembleDebug` (adapt module and variant). Use the existing workflow where possible. Do not assume a build or test ran. Report actual results and tests not run. Android Auto/DHU/device checks are separate from CI.
- After two equivalent failures, reassess; stop non-progressing loops. Save a checkpoint and report blockers, rather than repeating failed operations. Complete independent work.
- Update the canonical issue with changes, commit/PR, evidence, artifacts, tests, blockers and next steps; update `PROJECT_STATE.md` at meaningful handoffs. If issue access is unavailable use `SESSION_HANDOFF.md` or return a copyable report. Do not duplicate competing records.
- Finish with `INCARICO [ID] CONCLUSO/SOSPESO — TORNA ALLA CHAT MADRE`. Leave acceptance verification to the direction unless explicitly assigned. Do not initiate unrelated tasks.

## Repository-specific setup
The manager must verify and document the actual module(s), Gradle/AGP/JDK, SDK/NDK, build variants, test commands, release policy and required permissions in `ARCHITECTURE.md` before first execution. Do not treat template defaults as verified repository facts. Preserve existing AGENTS.md rules when adopting this template; reconcile instead of overwriting.

## H24 handoff
For authorized H24 projects, at every meaningful operational turn publish the H24/1 delivery using H24_INTERFACCIA.md, including partial/blocked results, and read the matching decision next time. Use existing issue, stable task/revision; verify publication, origin, policy, assignment, no concurrent writer, no duplicate dispatch. ACK/comment is not activation. If no access report NOT TRANSMITTED. Preserve suspended projects. No new CI, deployment or device tests from documentation changes.

## Universal core invariant (H24-U1)
Read H24_UNIVERSALE.md before H24 work. Keep shared code, prompts, wake and dispatch independent of any actual project, repository, issue, task or identity; resolve authorized registry data. New instance of a supported adapter must need configuration only, not a new timer or code. Keep Android-specific rules in app assignments. Test isolation, pauses and idempotency with fictional projects; preserve evidence and rollback. Never infer universal access or resume suspended projects.

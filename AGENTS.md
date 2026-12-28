# Working on Mobile Agent

## Resume

Read the user's current brief, [progress](docs/progress.md), [architecture](docs/mobile-agent-architecture.md), [scope](docs/scope.md) and [build instructions](README.md). Inspect `git status -sb`, `git log -5 --oneline`, `git diff --stat`, `git diff --cached --stat` and both diffs. Preserve uncommitted work. Keep this file current when verification or safety boundaries change.

## Boundaries

- **Implemented.** Keep one Kotlin source root under `app/src/main/kotlin/dev/local/mobileagent`. Default and `-MobileAgent` build the same APK. Keep the launcher exported and review private. No permissions or queries. Do not revive deleted variants to provide integrations.
- Require consent, the exact single app grant, a visible Stop, separate approval and fresh observation. Bind the source, node identity, revision, operation and destination. Revoke on any uncertainty. Check focus, lock, protection, clipping and visibility before reading. Test user overrides and reentrant callbacks. Never retry an uncertain dispatch.
- Keep all actions typed and registered. Models may propose only. No shell, URLs, credentials, arbitrary text or coordinate control. No hidden automation, accessibility service, capture, microphone, background services, cloud client or persistence. Recheck official policy and platform behavior before introducing new capabilities.
- Use installed tools. Obtain separate authorization before downloads, installations, deployments, new providers, accounts, devices or data transmission. Only verified project code may be pushed to the authorized private `yaswanthsetty/mobile-skydive-agent` origin. Never commit machine paths, signing keys, models, logs, UI content or build outputs.
- **Synthetic-only.** No prior emulator authorization transfers to this app. Use only explicitly approved disposable offline profiles and named APKs. Never touch a physical device, unexpected window or system error. Require user 0, a matching absolute AVD path, completed boot, stock launcher or exact owned activity, matching signed hashes and offline route checks. No external accounts.

## Verification

**Host-tested.** Follow the PowerShell commands in README sequentially. Run `build.ps1 -TestOnly`, the Python tests and the full build. For changes to Android surfaces or instrumentation, also build the separate signed test APK locally with the two documented scripts. Keep signed test copies isolated. Do not call a compilation an instrumentation pass.

**Implemented.** The Python driver checks metadata only. It cannot install or launch a test. Preserve the pre-launch readiness, user, focus and artifact guards. An inconclusive or interrupted run is not a pass.

Before removal, map dependencies and replacements, extract safety logic, test the affected paths, then rebuild after pruning. Review explicit paths, run `git diff --check` and `git diff --cached --check`, commit verified milestones and confirm remote main matches local HEAD. Record evidence, source revision, failures, cleanup and remaining risks in progress. Treat historical results as specific to their original package and revision.

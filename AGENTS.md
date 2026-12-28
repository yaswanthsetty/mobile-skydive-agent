# Working on Dayplan

These instructions apply throughout this repository. Keep this file current when the build, safety boundaries, variant layout or verification workflow changes. Keep dated evidence and pending work in [docs/progress.md](docs/progress.md).

## Resume safely

1. Read the current user request, the **Resume here** section and open acceptance criteria in [docs/progress.md](docs/progress.md), [README.md](README.md) and [docs/scope.md](docs/scope.md). The report is design input. Repository code and reproducible checks establish behavior.
2. Run `git status -sb`, `git log -5 --oneline`, `git diff --stat` and `git diff --cached --stat`. Inspect unfinished changes before editing. Preserve existing work. After an interruption, confirm which commits reached the remote and rerun checks whose results are missing.
3. Select the highest-value authorized acceptance gap. State the plan before major architectural changes. Work in small verified milestones. If one item needs approval, record the exact blocker and continue independent local work.

## Authorization and privacy

- Use installed tools. Ask before new downloads, installations, deployments, external accounts, providers or data transfers. Existing permission to push project code applies only to the private GitHub repository `yaswanthsetty/mobile-skydive-agent`. Never commit secrets, private data, raw UI or audio, local paths, signing material or build artifacts.
- Test only on explicitly authorized disposable offline emulators with synthetic data. Permission for one profile, variant, fixture or lock test does not automatically cover another. Never use physical devices, real accounts or credentials. Do not bypass platform restrictions or interact with an unexpected recipient.
- No hidden automation, arbitrary commands, free-form entry, coordinate gestures, cross-app observation, capture, overlay, microphone or cloud access in Agent Preview. The Python emulator driver is test-only. Keep its device, package and foreground-window checks intact.

## Engineering boundaries

- Follow [the approved assistant plan](docs/assistant-plan.md). Keep the integrated assistant under `app/src/assistant` and its host tests under `app/src/assistantTest`. Compile the shared safety checks separately with the assistant's own `Owner.kt`. Never broaden the owner check to accept multiple app IDs. Local draft verification requires a fresh read and does not prove an external action.
- Pass only an explicit user turn to `RequestInterpreter`. Source text is data. A `Suggestion` cannot authorize an action. Keep grammar and fake response tests separate from live model evidence and review the recognized language for unintended commands.
- Keep `ComparisonDisclosure` offline. Its in-memory receiver belongs to host tests only. Never send a full source, draft, user prompt or unrelated fields. No model SDK, network permission or provider is authorized by these tests.
- Preserve ordinary Dayplan in `app/src/main`. Keep voice in `app/src/voice`, Agent Preview in `app/src/agent`, instrumentation in `app/src/androidTest` and the isolated receiver pair in `app/src/fixture`. The preview shares the ordinary app ID and replaces it on a test emulator. The preview review activity stays non-exported.
- Use the owned UI tree first. The preview controller in `AgentSession.kt` owns typed proposals, single-use tickets, deadlines and result verification. The Android adapter in `AgentPreviewActivity.kt` checks the live widgets. Keep the dispatcher closed to arbitrary targets. Never silently expand the allowlist, permissions or component surface.
- Require explicit per-run consent, the narrow app grant and separate approval for each preview action. Show the exact operation, destination and data. Bind approval to unchanged source state. Verification evidence is never authority for another action.
- Keep Stop visible and actionable. Revoke on user override, Back, pause, lost focus, lock, timeout, protected or sensitive content, unsupported windows, ambiguous or clipped controls and unexpected state. Ignore stale callbacks. On uncertainty after dispatch, report unverified and never retry automatically.
- Verify effects through a fresh read after layout. Distinguish a verified local change, synthetic fixture delivery, an intercepted result, a recipient return and a confirmed external effect. A launch or return cannot prove an event save or Maps result.
- Keep a failed preflight separate from an exception after a launch attempt. Preserve `Handoff.Dispatch` outcomes and reject backward elapsed time. For the isolated sender and receiver, require user 0, the expected activity and package, the same focused window across each read and the exact available Stop, Cancel draft or Close test dialog control.
- For the two-screen preview, keep each visible text label unambiguous for accessibility. Run `agent-labels` when changing setup, review or summary widgets. Exercise a changed label during selection, on the approval tap and before read-back. Keep the preview-specific checks scoped to this source set.
- Test setup expiry separately from approval expiry. Use `agent-trip-grant-timeout` for a partial grant and `agent-timeout` and `agent-trip-timeout` for the two armed reviews. The checked row may survive cancellation. No grant or approval may survive it.
- Run `agent-trip-grant-interrupt` for Stop and Home before review and `agent-trip-interrupt` for Home and rotation after review starts. Check only focus metadata on Home. Refuse other launchers or users without reading their trees or sending further input.
- For process lifetime changes, run `agent-trip-restart` on an approved disposable profile. Home should return to the original window. A forced restart must establish a new process and window with no restored grants, approval or verification. Do not clear storage to make the restart check pass.
- Test task recreation separately during summary approval (`agent-trip-recreate`) and after verifying both summary fields (`agent-summary-recreate`). Only these suites ask Android to terminate the background preview for user 0. Recheck the installed target and Home focus first. Require the same task and activity record, a new process and window, empty rows and fresh authorization. A refusal or ignored stop is inconclusive. Never escalate to a device-wide stop.

## Offline verification

Use the shared `ReviewDeadline` in `GrantWindow.kt` for setup, checklist and preview sessions, budget reviews, voice turns and Assistant checks. Preserve independent durations (12 seconds for voice, 60 seconds for review and five minutes for custom keypad data). Test a regression between two valid readings, even if both are ahead of the start time. A clock failure must revoke authority and a failure after dispatch must leave the outcome unverified.

Use PowerShell 7 at the repository root. Use installed paths for `JAVA_HOME`, `KOTLIN_HOME` and `ANDROID_HOME` or the corresponding build flags. See [offline prerequisites](README.md#build-and-test-offline). Run builds sequentially because they share outputs in `build/`.

```powershell
.\build.ps1 -TestOnly
python .\tools\test-emulator-check.py
.\build.ps1
.\build.ps1 -VoicePreview
.\build.ps1 -AgentPreview
.\build.ps1 -Assistant
git diff --check
```

Full builds include JVM tests, Android SDK interface tests and packaged DEX and manifest checks. Run the affected variants and all four for shared or isolation changes. Update `build.ps1` and `tools/check-manifest.ps1` together for any approved component change. Add failure-path tests beside success cases. Check `tools/build-fixtures.ps1` when changing shared sources.

The [Local Assistant](README.md#local-assistant) uses `dev.local.assistant`, never the Dayplan package. Its separate test signer uses `-Assistant`. Run `assistant`, `assistant-timeout`, `assistant-interrupt`, `assistant-compare` and `assistant-retention` only on an explicitly approved offline API 36 profile with the exact signed copy. They use the launcher and private review controls without instrumentation. Verify the visible source, operation, result and cleared grants independently from status. Test the five-minute retention limit separately from Stop and approval expiry. Keep synthetic examples separate from evidence of real speech, model, sharing or recipient behavior.

For approved emulator work, follow the [preview instructions](README.md#agent-preview). Verify the serial, absolute AVD data path, guest API, offline settings and installed APK identity. Use one UI suite at a time. Start with `agent`, `agent-ui`, `agent-summary` and `agent-trip`. Run the timeout, interruption, split-screen and compact checks on their documented fixtures. Restore temporary display settings even after failure. Stop only the verified temporary profile and remove only its confirmed disposable scratch files and keys.

Treat a missing focus result as a failed run. Check the foreground owner and guest readiness before a new attempt. Never click through a system error or a different app to make a fixture pass. Confirm portrait lock after boot as well as after a display reset, before starting `agent-trip-interrupt`.

Before installing on a fresh profile, wait for boot to finish and check the guest data setting as well as airplane mode, Wi-Fi and both route tables. For preview tests require Android user 0 and the specific launcher or review activity before reading the UI tree. On return from Home require the original review window before inspection and confirm it still owns focus afterwards.

Finish memory-intensive builds before booting an emulator. A completed boot property alone does not establish guest readiness. If radio setup fails or System UI is unresponsive, withhold installation and UI input. Check the expected launcher focus and all offline settings again after recovery.

## Evidence and delivery

Keep numeric time blocks and laptop comparisons inside the private Assistant review. Neither accepts text from other apps. Test `assistant-block` with an invalid date, leap day, UTC rollover and cleared fields. Run `assistant-block-interrupt` for Home before and after verification. Use `assistant-grant-timeout` to test partial consent separately from the armed review. The two entry modes share the non-renewable five-minute `EntryLifetime`. Preserve it across result verification and clear custom data on Stop.

For reproducibility, record the source revision and any uncommitted test harness changes separately. Keep matching local signed app and runner copies until the last check completes. Recheck rotation after changing display size. A stopped or missing test session is not a pass.

When editing the emulator driver, run the Python host suite first. Preserve checks on the full preview tree before filtering by text, confirm the same focused window across each read and accept only one exact instrumentation completion. Retest the affected launcher and instrumentation paths separately on an authorized profile. Record parser-only evidence separately from device behavior.

Keep the expected disclosures and control states in the driver independent of the app. Match preview tap labels exactly and reject malformed or negative bounds. If preview copy changes, review both the displayed action and the driver expectation before testing.

Check that every observed preview tree has exactly one enabled, clickable Stop button. Never accept a status starting with “Stopped” as a substitute. Validate the complete idle checklist before granting consent and after cancellation or recreation, including cleared grants, expected row states and absence of approval.

Update the acceptance backlog with the tested revision, environment, exact suites, outcomes, remaining gaps and next safe step. Separate host, instrumentation, visible emulator and targeted retest evidence. Never infer parity, policy approval, hardware support or phase completion from a build. Recheck current official policies and API documentation before relying on a new platform capability.

Review the diff, stage explicit files, run `git diff --cached --check`, then commit and push verified milestones to the authorized origin. Confirm local HEAD and remote main agree. If interrupted, leave a concise handoff in `docs/progress.md` with push status, unresolved failures and remaining approvals. Do not store transient emulator identifiers or machine-specific configuration in this file.

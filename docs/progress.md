# Mobile agent progress and acceptance criteria

No phase has passed device acceptance. The report is a source of product goals. Its architecture, timelines and benchmark claims are not acceptance evidence. See [policy and API checks](scope.md).

| Phase | Verified scope | Evidence still needed |
| --- | --- | --- |
| 1 · Local actions | Time budgets, required stops, approved dispatch, isolated receiver delivery, local drafts and custom comparisons | Delivered obscuration flags and real Calendar or Maps outcomes |
| 2 · Perception and voice | Owned widget tree, offline vocabulary and 90 synthetic request cases, Android permission denial | Live source safety, authorized offline speech, interruption and microphone teardown. No model or streaming provider configured |
| 3 · Guide and safety | Guide rendering, Stop, manual override and Back reversal on Android 14 and 16 | Physical displays and independent overlay delivery |
| 4 · Integrations | Scoped intents, read-only AppFunctions availability and a simulated minimal disclosure | Caller eligibility, independent outcome evidence, model and provider qualification |


## Resume here · 2026-12-28

**Shared deadline regression (base `3c36f6f`).** The earlier `7fd99ad` change covered setup grants and Assistant reviews. The checklist, Agent Preview actions, time-budget approval, voice turns and keypad lifetime now also reject unavailable, negative or backward elapsed readings. Windows builds against API 36 passed sequentially for Agent Preview, Assistant, Voice Preview and ordinary Dayplan with SDK and DEX checks and 20, 21, 19 and 18 negative manifest checks. Host runs passed 31 session, 32 planner, 110 agent, 85 assistant, 90 synthetic command and 29 two-source cases plus voice, disclosure and retention checks. Python passed 42 tests. Clock faults were simulated on the host. Stale partial and final voice callbacks performed zero payload reads. No microphone was used.

The isolated pair built and passed `-VerifyExisting` with 8 sender and 12 receiver negative manifest cases, two accepted drafts and 36 field rejections. Neither fixture was installed. On the first boot of the separately approved Preview profile, the phone service was unavailable and System UI was unresponsive. Mobile data remained enabled in settings. Withheld installation and input, stopped only that emulator and restarted the same empty profile after the builds finished.

**Two-source review (`3c36f6f`).** Assistant rebuilt offline on Windows against API 36 with the existing 85 Assistant tests, 90 command checks, SDK, DEX and 21 negative manifest checks. Another 29 host cases used synthetic Kotlin panels with the real local task controller. A revision change with identical values stopped the old ticket. After a different weight became available, fresh grants produced a new recommendation and the old approval did nothing. Unsafe panels, duplicate selections, malformed offers, elapsed deadlines and interrupted reads were refused. A source change during final verification left one write unverified. No emulator run covered this code.

The two panels are a trust contract for future owned Android widgets. The adapter must provide stable identity, non-reused revisions, trustworthy eligibility before any read and a foreground poll or immediate invalidation on change. The 60-second window starts with the first panel. Without an Android adapter there is no live observation, automatic expiry callback or independent provenance evidence. The manual keypad does not use the panel contract.

**Time blocks (base `7fd99ad` plus the time-block changes).** Windows offline Assistant build passed with SDK Platform 36, Build Tools 36.0.0, 85 Assistant tests, 90 synthetic commands, existing host and SDK suites, DEX checks and 21 negative manifest cases. The keypad accepts a date, UTC start and duration. Only Focus time and Break can be proposed. Host cases include invalid dates, partial and overlong values, bounds, midnight, a changed duration before approval and an end outside 2000–2099. The comparison and time-block keypads use the same absolute five-minute lifetime.

On a fresh approved Google APIs API 36 x86_64 revision 7 emulator, 1080×2400 at 420 dpi, the initial portrait read was free. Reapplied and confirmed portrait lock before installation. Verified user 0, airplane mode, Wi-Fi and mobile data disabled, no IPv4 or default IPv6 route and installed APK hash. Installed only the locally signed Assistant. These are visible launcher tests without instrumentation.

- `assistant-block` refused 29 February 2027, then verified a 30-minute Focus time draft from 23:45 UTC on leap day 2028 to 00:15 UTC on 1 March. Stop cleared all fields.
- `assistant-grant-timeout` observed partial consent, waited 62 seconds, verified both grants cleared and refused the app grant alone. Fresh consent and grant permitted review, then Stop canceled it.
- `assistant-timeout` independently checked armed review expiry after 62 seconds and refusal without renewed grants.
- `assistant-interrupt` verified Back and Home revoked the sample review. `assistant-compare` checked invalid input, tied weights, the exact cheaper draft and Stop. `assistant` verified all six sample drafts.
- The added `assistant-block-interrupt` suite verified Home cleared both a pending and a verified midnight Break draft. Returning to the same window required reentry, fresh grants and approval. The initial driver passed 41 Python tests and the extended driver passed 42. The five-minute comparison wait was run on the earlier build only.

Rechecked offline state and APK identity, stopped the dedicated emulator and server and verified removal of the profile and temporary signing material after a boot log lock released. Time blocks are session-only drafts. No calendar app, scheduling, real contact, account or model was involved. The device runs exercise elapsed deadlines, while rollback and clock failures remain host simulations.

**Deadline hardening (base `a6e727c`).** Shared setup grants and Assistant reviews now reject an unavailable, negative or regressing clock, including a rollback still ahead of the start. Host tests cover refusal before dispatch, uncertainty during read-back, replay and simulated disclosure. Windows offline API 36 builds passed sequentially for Assistant, Agent Preview, Voice Preview and ordinary Dayplan with DEX and manifest checks (21, 20, 19 and 18 negative cases respectively), SDK checks, 26 session, 32 planner, voice, 105 agent and 71 assistant tests plus 90 synthetic commands and contract checks. The isolated pair built and passed `-VerifyExisting`, including 8 sender and 12 receiver negative manifest cases. No clock fault was injected on Android. The earlier retention evidence below predates this change.

The [approved assistant plan](assistant-plan.md) defines the new increments and release criteria across the four existing phases. The assistant remains offline. All temporary profiles for the assistant and synthetic pair have been removed.

**Targeted retention retest.** On `aebe719` (Assistant and driver unchanged since `c792520`), `assistant-retention` passed on a separately approved Google APIs x86_64 API 36 revision 7 emulator, 1080×2400, 420 dpi, portrait, user 0. Verified airplane mode, Wi-Fi and mobile data off, no IPv4 or default IPv6 route and installed APK hash. Only Local Assistant was installed for this test. The launcher flow refused invalid input and tied weights, verified Laptop B at 950 g and USD 600, then received no more input. At the check 310 seconds from the first valid keypad batch, the original window showed the empty keypad without draft, grants or approval. This measures visible clearing by the second read, not exact deletion time or memory erasure. No instrumentation or other suites ran on this profile. Rechecked offline state and APK identity, stopped the emulator and dedicated server and removed its profile, logs, signed test copy and temporary keys.

**Synthetic handoff retest.** Built the isolated pair with `4b8f78a` handoff sources. The `c792520` driver exercised the pair on a separately approved, temporary API 36 Google APIs x86_64 revision 7 profile at 1080×2400, 420 dpi and locked portrait. Verified offline guest settings, no IPv4 or default IPv6 route, user 0 and both installed test-only APK identities. No ordinary apps, Assistant or instrumentation were installed. Results were visible launcher checks with synthetic data.

| Suite | Verified result |
| --- | --- |
| `fixture` | Refused missing grants, canceled with Stop, verified both exact receiver templates and fresh grants on return, rejected an unsupported third stop. |
| `fixture-unavailable` | Removing receiver availability at approval blocked dispatch. Restored the default receiver state and required a new review. |
| `fixture-interrupt` | Back, stopping the receiver process and rotation cleared authority without claiming a save. Portrait lock was restored. |
| `fixture-plan` | Stop preserved three stops. Local approval produced a verified two-stop plan. Separate consent and approval were required for delivery. Receiver cancellation preserved that plan. |
| `fixture-dialog` | The visible second window canceled review and removed the grants. Water stayed unchanged during the dialog and responded before and after it. Android reported `no-sender` as the touch target result. Delivery of obscuration flags to Dayplan remains unproven. |

Rechecked portrait, offline state and both APK identities. Shut down the test-pair profile and its dedicated server, then removed the disposable AVD, logs and pair outputs. Pre-existing files were left in place. These results do not reproduce an exception inside Android's launch call. That branch remains host-tested. No real Calendar, Maps or account was used. See [local model admission](scope.md#local-model-admission--2026-12-28) for the separate diagnostic data and dependency review required before any model integration.

**Comparison lifetime (`c792520`).** The API 36 Assistant build passed with an absolute five-minute retention window from first keypad use. Host checks passed for activity without renewal, expiry, replacement, delayed callback, Stop, failed scheduling and backward time. Python passed 39 tests including the simulated wait after read-back. The timer does not change the 60-second approval limit.

**Handoff regression (`4b8f78a`).** Dayplan distinguishes refusal before dispatch from an uncertain launch attempt. A negative, backward or unavailable elapsed clock invalidates review. Host tests cover exceptions during staging and launch, Stop during launch and replay. All four unsigned API 36 builds passed sequentially with the installed toolchain, including 32 planner cases, 68 assistant cases, the 90 synthetic command checks, disclosure tests, SDK checks and manifest negative cases (18 ordinary, 19 Voice Preview, 20 Agent Preview, 21 Assistant). The isolated sender and receiver built and passed `-VerifyExisting`. The receiver field oracle accepted two exact drafts and rejected 36 invalid cases. Manifest mutations rejected 8 sender and 12 receiver cases.

**Driver.** After fixing a Python indentation error, 38 host tests passed. The fixture driver requires user 0, an expected activity, the same window before and after the read, every node under the expected package and an enabled exit.

**Offline disclosure contract (`827e02d`).** The API 36 assistant build passed its existing JVM and SDK checks, DEX, 21 negative manifest checks and the new in-memory disclosure tests. Only the chosen measure and two values reached the test receiver. Event and message input, mixed grants, altered preview, expiry, Stop, replay, changed source, unsafe environments and mismatched responses failed closed. No live UI or transport exists for this contract. Provider, endpoint, retention, cost, network build and independent approval remain open.

**Request interpretation (`7a8858f`).** The API 36 assistant build passed including 21 negative manifest checks. A subsequent host-only integration test brought the JVM assistant count to 68. Separately, 90 synthetic cases passed (ten base phrases per workflow, each tested directly, with a polite prefix and simulated classifier response, and with an unsafe suffix). The gate also rejected stale, mismatched and extra output and requested clarification on missing priorities, reply choices or facts. The host workflow refused to apply a recommendation after the source changed and required fresh approval. These are grammar and mock tests, not a held-out model benchmark. No microphone, keyboard or model is wired to these phrases. No emulator test was performed on this revision.

**Custom comparisons (`2d28051`).** On `87f3bc9` plus the comparison changes, the assistant build passed 67 assistant JVM cases, the existing JVM suites, the Back interface test, DEX checks and 21 negative manifest checks. The updated driver passed 35 Python tests. With the updated APK verified against the signed copy on the same isolated emulator, `assistant-compare` refused a zero input and tied weights. Choosing price yielded exactly Laptop B, 950 g and USD 600 against Laptop A at USD 700. The expected local draft matched and Stop cleared all four fields. `assistant-interrupt` separately confirmed Back and Home canceled an armed sample event review and a grant-free retry stayed blocked.

**Regression and cleanup.** The comparison build also passed `assistant-timeout` and all six `assistant` launcher flows. No instrumentation or external effect was tested. Stopped the verified profile and its dedicated ADB server. Cleanup completed on retry after a locked log and a temporary approval review limit. Confirmed removal of the disposable AVD, logs, signed test copy and signing key. Any new device run needs separate approval.

**Assistant activity and packaging (`87f3bc9`).** On core `9ecbb9e` plus the new UI and driver, all four unsigned variants passed sequential builds, JVM, SDK interface, packaged DEX and manifest checks. The assistant passed 21 negative manifest cases. All three mixed variant pairs failed as expected. Python passed 34 tests including incorrect result and wrong-window refusals.

**Visible API 36 run.** With separate approval, installed only the signed Local Assistant on a new temporary offline Google APIs x86_64 revision 7 emulator, 1080×2400 at 420 dpi, locked portrait, user 0. The initial guest was still starting and the extra loopback proxy was unavailable. The emulator used restricted user networking. Waited for boot, verified airplane mode, Wi-Fi and mobile data off, no IPv4 or default IPv6 route and exact signed APK identity before testing. The `assistant` suite passed six local drafts, both event choices, both comparison priorities and both replies. It checked the source, proposal, approval, result, Stop, missing or partial consent and revocation. `assistant-timeout` passed a separate 62-second wait and refused immediate reuse. Launcher tests only, no instrumentation, model, speech or external action.

**Baseline at `cc2e8df`.** Confirmed private main, clean local tree and 32 passing Python host tests. On Windows with installed Android Studio JBR and Kotlin, SDK platform 36 and Build Tools 36.0.0, the JVM suite and ordinary, Voice Preview and Agent Preview builds passed sequentially. Packaged manifest negative checks numbered 18, 19 and 20 respectively. These were host and packaging checks only.

**Assistant core, milestone 1.** In `9ecbb9e`, `build.ps1 -TestOnly` passed the existing JVM suites plus 62 assistant checks with a fake surface and clock. These include exact event, comparison and reply outputs, ambiguous times, incomplete facts, owner checks, reentrant Stop, replay and incorrect read-back. No model or external app is involved. Next, test numeric comparisons and interruptions on this profile under the subsequent update approval.

## Earlier handoff · 2026-12-27

**Handoff.** Android 14 cold starts and task restoration passed on the approved preview and runner. The Stop fix (`5f1dc6c`), verified-summary restoration suite (`6951b01`) and negative read-back test (`b2e12b3`) were pushed to private main. There were no production code, permission or allowlist changes. The original display size and portrait lock were restored. The disposable emulator was stopped and its profile, signed copies, keys and logs removed.

**API 34 targeted reruns.** The driver in `6951b01` passed `agent-trip`, `agent-trip-grant-interrupt`, `agent-trip-interrupt` and `agent-split`. Three 62-second waits passed. `agent-timeout` left both rows empty. `agent-trip-timeout` preserved the checked pass without navigation. `agent-trip-grant-timeout` rejected the late app grant alone and permitted a fresh review followed by Stop. At 1080×1100, `agent-compact` refused the clipped review. These results apply to the synthetic preview only.

**Next evidence.** The new post-summary recreation case ran on API 34 only. API 36 has evidence for recreation during approval. The next independent Phase 1 gap is second-window touch handling. Testing the separate synthetic sender and receiver with their visible dialog needs a separately approved profile and installation. Keep routing, app-observed obscuration flags and cancellation as separate results. The earlier API 36 run did not prove flag delivery. Real Calendar and Maps effects still need account-free, independently verifiable fixtures.

**Lifecycle regression evidence.** The [runtime test matrix](scope.md#agent-preview-lifecycle) distinguishes Home, rotation, cold starts and background process recreation. After `6951b01`, all 32 Python tests passed. The added host case supplies a false verified status and a wrong Travel bag value. Read-back failed before the driver could send Home or request process termination. The synthetic navigation approval occurred only once. This corruption was simulated on the host.

**Android 14 task restoration.** With driver `5f1dc6c`, `agent-trip-recreate` passed during an armed summary review. The new `agent-summary-recreate` test also passed after separate approval and independent read-back of both displayed fields. In each case, after Home and Android's targeted background process termination, the activity record and task matched the originals, while both process and window changed. The returned UI was the empty checklist with Stop and neither approval nor grants. Immediate review failed. This is controlled process recreation on API 34. It establishes visible state only, with no evidence about persistent storage, task snapshots or actual memory pressure.

The updated driver passed 31 Python tests. Host simulations cover both recreation cases and reject attempts to run the process operation on a different suite or package. `agent-ui` passed a targeted Android 14 repeat with the exact Stop check and `agent-labels` passed all seven instrumentation cases.

**API 34 cold restart.** The stricter driver passed `agent-trip-restart` on the unchanged APKs. During the initial review and again during summary review the launcher forced a cold start without clearing storage. Each restart produced a different process and window. Both rows and both grants were clear. No approval or summary remained, and immediate review without fresh consent failed.

**Android 14 process checks.** Both test APKs were rebuilt from `a0bd93d` with the installed SDK 36 and Build Tools 36.0.0. Host results were 105 agent, 24 session and 30 planner cases, voice and SDK checks and 29 Python tests. Both signatures and the signed payload comparison passed. The preview passed packaged DEX checks and 20 manifest rejection cases before and after signing.

Only Agent Preview and its test runner were installed on a fresh disposable Google APIs x86_64 API 34 revision 14 profile, 1080×2400 at 420 dpi. Both installed hashes matched. The guest had airplane mode on, Wi-Fi and mobile data off, no IPv4 or default IPv6 route and no microphone grant. The guest Bluetooth radio was disabled during setup. `agent` passed 14 checklist cases and `agent-summary` passed 15 navigation cases. The visible `agent-ui` and `agent-trip` checks passed consent, cancellation, separate approval, both displayed values, return and manual edit revocation.

**Stop regression in the driver.** While the above suites ran, a host test reproduced a false positive in the idle checklist check. A screen with only a “Stopped” status and no Stop button would allow the driver to attempt consent. The updated driver requires one exact, enabled and clickable Stop on every preview tree read. It checks the complete idle checklist, including the status, disclosure, expected rows, cleared grants and absence of approval. All 30 Python tests passed. This was a synthetic test-harness failure. No missing Stop was observed in the APK.

### Earlier Android 16 run with process tests

**Handoff.** The approved API 36 two-screen retest and lifecycle checks passed. The driver and host test milestones `25621b1`, `5351bc0` and `f7f05e8` were pushed to private main. The final driver adds task recreation. After sharing the Home and process checks, targeted reruns of `agent-trip-grant-interrupt` and `agent-trip-restart` passed. Instrumentation refused a clipped review in `agent-compact` at 1080×1100. The original 1080×2400 display and portrait lock were restored. The temporary profile, signed copies, keys and logs were removed. No application code, permissions or production allowlist changed.

The earlier API 36 dialog did not establish receipt of Android obscuration flags. Real Calendar and Maps effects still require independent confirmation. No live provider, account, audio or deployment is authorized.

**Android 16 task restoration.** The new `agent-trip-recreate` driver passed against the unchanged `7137f9d` APKs. It sent Home during summary approval and used Android's background process command only for the verified preview package and user 0. Android returned to the original task and activity record in a new process and window. Both rows were empty, the summary and approval were absent, both grants were clear and requesting review without consent failed. This is controlled process recreation after Home. It does not establish behavior under actual memory pressure or identify which lifecycle callback cleared the approval.

The 29 Python tests include rejections of a changed task or activity, missing process turnover, wrong Home focus, unexpected user and changed target. No host assertion alone counts as a successful Android recreation.

**API 36 real-time checks.** The same profile passed `agent-timeout`, `agent-trip-timeout` and `agent-trip-grant-timeout`. Each waited 62 seconds. The first left both rows empty. The second preserved the checked pass without opening the summary. Expired partial consent could not authorize review with a late app grant. Fresh setup and Stop still worked.

**Controller replacement.** Two JVM tests use a new controller on the identical in-memory adapter and widgets. An old ticket cannot approve or verify a fresh click, and a verified checklist cannot authorize summary navigation in a new controller even with new grants. All 105 agent, 24 session and 30 planner cases passed alongside voice and SDK checks. The preview APK rebuilt with the same payload as the signed test APK. These are host simulations independent of the Android 16 cold-start evidence in `5351bc0`.

**API 36 cold restart.** On the same `7137f9d` APKs, `agent-trip-restart` interrupted each armed review in turn using the preview test launcher’s force-stop option. Each time, the driver confirmed a new process and window, an empty checklist, no approval or grants and a refused immediate review. No app storage was cleared. This tests a forced cold start. OS task restoration after low-memory eviction is untested. All 28 Python tests passed, including refusals for a reused process or window, an ambiguous process list and an unexpected activity.

**Targeted retests.** The revised driver in `25621b1` passed `agent-ui` again and `agent-labels` passed all seven instrumentation cases. The same installed APKs also passed `agent-split`, revoking the active approval and refusing entry in split screen.

**Android 16 exact review and return checks.** With the revised driver and the same `7137f9d` APKs, `agent-trip` passed both exact reviews and field checks, cancellation, return with no grants and revocation on edit. In `agent-trip-grant-interrupt`, Stop and Home cleared both selected grants before review. Immediate review failed until fresh setup. In `agent-trip-interrupt`, Home canceled an armed review and rotation cleared checklist verification and grants. Both Home tests confirmed the original review window before reading it again. Portrait was restored.

**Android 16 baseline.** Built Agent Preview and the instrumentation runner from `7137f9d` using the installed SDK 36 and Build Tools 36.0.0. Passed 103 controller, 24 session and 30 planner cases, voice and SDK checks and 24 Python tests. Both APK signatures, signed payload comparison and packaged DEX checks passed. Both versions of the preview manifest passed 20 negative checks each.

The fresh API 36 Google APIs x86_64 revision 7 profile used emulator 36.1.9, 1080×2400 at 420 dpi. The first isolation check refused the fixture because the guest mobile data setting was still on. After explicitly disabling data, the guest reported airplane mode on, Wi-Fi and mobile data off and no IPv4 or default IPv6 route. Only the two approved APKs were installed. Both installed hashes matched and no microphone access was granted.

The unchanged APKs passed `agent` (14 checklist cases), `agent-summary` (15 navigation cases) and `agent-ui` (visible consent, Stop, outside touch, Back and read-back). The driver was being extended separately. A failing Python test showed it could request a tree for a different activity under the same package. The revised driver checks the user and specific activity first. A returning window must match its original token before the tree request. All 27 host driver tests then passed. These tests simulate refusals and do not observe a second user on the device.

### Earlier Android 14 run

The scoped API 34 checks below passed after fixture recovery. The targeted `agent-trip-interrupt` repeat with the new Home checks confirmed return to the same preview window, canceled navigation and reset verification after rotation. The final fixture had its original size and portrait lock. The emulator was stopped and its profile, test APK copies, logs and keys removed. The APK code and production allowlist did not change.

**Setup interruptions on Android 14.** `agent-trip-grant-interrupt` passed on the original `13eddb2` APKs. After the verified Day pass click, both consent and the Dayplan grant were visibly selected. Stop and Home each cleared both before review. Requesting review immediately failed. Two fresh selections then armed review and Stop prevented navigation. Home returned to the same preview window. The test driver checks only the Google APIs launcher’s focus metadata while outside Dayplan. Its 24 host tests include incorrect owner, wrong user, missing or ambiguous focus and a replaced preview window.

**Android 14 deadlines and screen sizes.** With the exact review checks from `3c09c44`, `agent-ui` and `agent-trip` passed again. Three independent launcher checks waited 62 seconds each. `agent-timeout` left both rows clear. `agent-trip-timeout` preserved the verified pass without navigating. `agent-trip-grant-timeout` cleared consent alone, refused review with just the late app grant, then allowed fresh setup and Stop. Instrumentation passed `agent-split` and the 1080×1100 `agent-compact` clipped-screen refusal. The original size and locked portrait were restored.

**Final read interruptions.** Added 16 host cases in `04a5db9`. The fake adapter changes the owner, focus, lock, secure flag, panel safety or deadline during the final read, signals an edit or throws. These cases cover both operations. Even with expected values available, the session must end unverified. Replaying callbacks after recovery must perform no more reads, clicks or navigation. The rebuilt preview passed 103 agent, 24 session and 30 planner cases plus voice and SDK checks. Its payload still matched the installed signed copy. Both signed and unsigned manifests passed 20 negative checks each. These are host tests, with no device credential or real lock involved.

**Android 14 rerun.** Built Agent Preview and its test-only runner from `13eddb2` with the existing SDK 36 and Build Tools 36.0.0. The host rerun passed 87 agent, 24 session and 30 planner cases plus voice checks. The preview build and both signatures passed. The signed APK had the same three payload files as the unsigned build plus signing metadata. Its manifest passed 20 negative checks. Both installed hashes matched. Only these two APKs were installed on the fresh Google APIs x86_64 API 34 revision 14 profile, 1080×2400 at 420 dpi. Airplane mode was on with Wi-Fi and mobile data off, no IPv4 or default IPv6 route and no microphone grant.

The initial checklist attempt failed. A diagnostic repetition confirmed the first case could not obtain focus. A Bluetooth system error dialog owned the foreground. Cold boot without virtual Bluetooth hardware did not resolve it. After turning off the guest radio through Android's Bluetooth manager and cold-booting the same profile with default virtual hardware, the system reported the radio off and the launcher focused. No dialog input or system package changes were used. This sequence establishes recovery on this fixture, not the underlying cause.

The revised driver reports a single canceled no-focus result without printing the runner payload. It checks locked portrait before launching the interruption suite as well as before Home. Both new host cases failed before the driver fix and all 20 then passed. The unchanged APKs passed the 14 `agent` cases and the visible `agent-ui` checks for missing consent, Stop, override, Back and one verified click.

**Two-screen checks.** Driver change `3e07444` was pushed. On the same APKs, `agent-summary` passed all 15 cases and `agent-labels` passed all seven, including five refusals and two unverified destinations. The visible `agent-trip` flow passed fresh approvals, cancellation, both read-only values, manual return without grants and edit revocation.

**Driver hardening.** A host regression reproduced the driver accepting a longer approval label by prefix. The driver now checks exact preview tap labels, the full disclosure, the expected deadline, both source rows, Stop and the state of all review controls. The shared tap parser rejects negative or malformed bounds. All 22 Python tests passed. These are harness changes. No new permission or app action was added.

On this profile, `agent-trip-interrupt` refused to start with free rotation. After locking portrait the next attempt stopped at the second rotation check before Home because the setting had reverted. After restoring portrait and observing it remain locked for 15 seconds, a targeted repeat passed with the stricter review checks. Home canceled the pending navigation. Rotation cleared prior verification and grants. Portrait was restored. The source of the rotation reset is undetermined.

### Earlier Android 16 run

**Handoff.** The API 36 two-screen checks passed within the synthetic scope below. The app fix `37de95f` and driver update `e5faaab` were pushed to private main. The final driver addition in this entry is `agent-trip-grant-timeout`. It passed on those APKs after waiting 62 seconds with consent alone. The checklist stayed checked, consent cleared and the late app grant alone could not arm review. Fresh selections armed review and Stop prevented navigation. All 18 Python tests passed again. The emulator was stopped and its profile, keys, logs and signed test copies removed.

This run did not demonstrate real assistive input, obscuration flag delivery or external Calendar or Maps outcomes.

**Independent test evidence.** The old launcher driver discarded unlabeled controls before inspecting their properties. A synthetic host test reproduced the omission. Driver `e5faaab` checks the preview nodes and window identity before accepting labels. It rejects ambiguous instrumentation completions and late interruption markers. All 18 Python tests passed, including malformed tree and completion cases and a mock verifying zero input on a late marker. On the unchanged `37de95f` APKs, targeted API 36 reruns of `agent-trip`, `agent-ui`, `agent-trip-interrupt` and `agent-labels` passed with the stricter driver. At 1080×1100, `agent-compact` refused a clipped review. Original size and locked portrait were restored. No new lock test was performed.

**API 36 two-screen regression.** Source `37de95f` passed the following checks on a fresh disposable Android 16 Google APIs x86_64 revision 7 profile. Only the local Agent Preview and its test runner were installed. The guest had airplane mode on, Wi-Fi and mobile data off, no IPv4 or default IPv6 route, and no microphone grant. No accounts, credentials or lock test were used.

| Check | Observed result |
| --- | --- |
| Host builds | Ordinary, voice and Agent Preview passed 87 controller, 24 session and 30 planner cases plus voice and SDK checks. Packaged DEX checks and 18, 19 and 20 manifest rejection cases passed respectively. Both isolated fixture APKs built locally with two exact drafts, 36 draft rejections and 20 manifest negatives. Neither was installed. |
| Instrumentation at 1080×2400, 420 dpi | `agent` passed 14 checklist checks. `agent-summary` passed 15 cases, including a changed source, each incorrect destination value and interruption after dispatch. `agent-labels` passed the seven regressions below. `agent-split` revoked the review and blocked a new preview in split screen. |
| Visible launcher | `agent-ui` and `agent-trip` passed consent, Stop, outside touch, Back, separate approvals, verified fields, grant-free return and manual edit revocation. `agent-trip-interrupt` canceled on Home and cleared previous verification and grants on rotation. Portrait was restored. |
| Real deadlines | `agent-timeout` and `agent-trip-timeout` each waited 62 seconds. The first left both rows clear. The second left Day pass checked without opening the summary. Neither retained approval. |

**Android 16 accessibility regression.** With the updated test-only runner and the `37bf3fe` app, the first `agent-labels` case failed. An enabled approval still opened the summary when its visible text said to open it but its Android content description said to go back. The preview now rejects content-description overrides on its text-labeled controls and fields. It also checks whether the approval is hidden from accessibility. A preview predicate runs inside the existing grant checks, including at selection. Other variants do not supply this predicate.

The corrected preview passed all seven synthetic `agent-labels` cases on the same API 36 profile. Five refused navigation, including a false grant label restored before starting review. Two conflicting destination labels left the result unverified. No screen reader or external accessibility service was used. These new cases have not run on API 34.

**API 36 baseline.** Rebuilt Agent Preview and the test runner from `37bf3fe` using the existing Platform 36 and Build Tools 36.0.0. The host passed 87 agent, 24 session and 30 planner cases, voice, Back, pre-draw and 15 Python checks. The signed preview payload matched its unsigned APK. Both signatures, both installed APK hashes, DEX separation and 20 negative manifest cases passed.

Before the fix, the original `agent` and `agent-summary` suites passed on the same profile. The visible `agent-trip` flow also passed. The baseline APK and instrumentation were unchanged while the host runner gained a separate label suite. See `ae5779a` for the initial instrumentation evidence.

### Earlier API 34 evidence

The two-screen preview passed its scoped offline API 34 checks. The final `agent-trip-timeout` run waited 62 seconds and preserved the checked pass with no navigation. `agent-split` passed again with the installed test runner check enabled. The emulator was stopped and its temporary data, signed copies, logs and test keys were removed.

**Current test boundary.** The Android 14 split-screen test shipped in `d68d0c1`. The preview APK is still built from `cb0c5ad`. The updated Python driver verifies the installed test runner's exact APK hash and test-only flag before instrumentation. Fifteen host tests passed, including missing, ambiguous and mismatched APK checks. Both local test signatures, the signed preview payload and 20 signed-manifest rejection checks passed. The shared hash helper's isolated sender and receiver path was not exercised on this profile.

The compact check passed on that preview. Resetting the display size released the rotation lock on this emulator. The interruption suite initially stopped at its portrait prerequisite. After restoring locked portrait, the Home and rotation cases passed and the runner restored portrait.

**API 34 retest.** The hardening changes were pushed as `cb0c5ad` and the [repository instructions](../AGENTS.md) as `868325d`. After the interruption, the existing temporary profile was cold-booted with guest network isolation. Both installed APK hashes matched the local signed copies. The same Agent Preview passed the original 14 instrumentation cases, all 15 trip summary cases and the stricter visible `agent-trip` flow again. Only the separate runner was then updated for `agent-split`. On Android 14 it verified revocation of an armed summary approval and refused entry from the focused adjacent preview launcher. These checks do not cover physical devices or the two-screen preview on other Android versions.

**Recovered hardening changes.** After the session interrupted at `c5f6081`, the two-field proposal, identity checks and stricter launcher assertions were still in the worktree. The preview now copies both approved values into the proposal. It rejects reuse of source panels or rows in another role. All three full builds passed with 87 agent, 24 session and 30 planner cases plus voice and SDK checks. Manifest checks rejected 18 ordinary, 19 voice and 20 Agent Preview mutations. Thirteen Python tests passed. The stricter API 34 launcher test checked exact labels, ordered read-only fields, Stop, manual return and the same foreground window. No permission or component changed.

**Two-screen Agent Preview.** Implementation `c5f6081` passed both the 14-case original instrumentation suite and the launcher flow through separate approval, navigation, return and manual edit revocation. The earlier API 34 baseline is recorded in `f31d934`. Added separate `CHECK_DAY_PASS` and `OPEN_TRIP_SUMMARY` operations within the preview only. The navigation must start from a verified, unchanged checklist. It consumes new grants and approval, and independently checks both destination fields on the next pre-draw. The host build passed 83 agent cases, 24 session cases, 30 planner cases, voice and SDK checks, 20 negative manifest checks and the packaged DEX and signature checks. Twelve Python runner tests passed.

On the same offline Android 14 profile, 15 new instrumentation cases passed. One verified the two fields and manual return, five refused before opening and nine reported unverified after interruption or an incorrect, inaccessible, clipped or protected destination. The tests counted a single initial pass click and no outgoing activities. These are local UI results only.

**Lifecycle tests.** The `c5f6081` APK also passed `agent-trip-interrupt` and `agent-trip-timeout` using the updated Python runner. Home canceled the review. Returning preserved the checked pass without grants. Rotation during another review cleared verification and left Stop visible. Portrait was restored. A separate 62-second wait left the checklist intact with no navigation or approval.

**Android 14 baseline.** Rebuilt `d05d6a6` from source using Platform 36 revision 2 and Build Tools 36.0.0. Passed 47 agent cases, the ordinary host tests, SDK checks, 20 manifest negatives and signature and payload checks. Only the Agent Preview and test runner were installed on a fresh offline API 34 Google APIs x86_64 revision 14 profile. The original 14 instrumentation cases, launcher flow and 62-second review timeout all passed at 1080×2400, 420 dpi. The separate 1080×1100 fixture refused the clipped review with Stop visible and both grants clear. Original size restored. No credential lock test on API 34.

### Earlier API 36 evidence

**Agent Preview.** Baseline `903d9d5` includes the voice payload checks below. The first opt-in preview (`7c98f59`) uses only its own two-row trip checklist. The ordinary launcher, manifest and app flows are unchanged by this preview. See the [gap analysis](scope.md#agent-preview-gap-analysis) and [reproduction steps](../README.md#agent-preview).

| Check | Evidence for the first preview build |
| --- | --- |
| Offline host | Both existing builds and `-AgentPreview` passed 24 session, 30 planner, voice and 47 agent cases. SDK Back checks ran on all three. Preview passed pre-draw cancellation and replay. Ordinary and voice builds passed AppFunctions checks. Twelve Python guard tests passed. |
| Packaged surface | 18 ordinary, 19 voice and 20 preview negative manifest checks. Each packaged DEX matched D8 output. Preview class descriptors were absent from both other APKs. Signed payloads matched each unsigned APK. |
| Instrumentation | On API 36 Google APIs x86_64 revision 7, 1080×2400 portrait at 420 dpi, 13 synthetic cases passed. One verified click, ten refusals and two interrupted or protected post-click outcomes. No external launches. |
| Visible flow | `agent-ui` passed missing consent, Stop, outside touch, Back, fresh grants and one verified click. `agent-timeout` waited 62 seconds with no action and cleared grants. These tests used the owned app and an offline temporary emulator only. |
| Remaining | At that revision, no physical device or API 34 or 35 runtime evidence. No external tasks, screen capture, model, voice, overlay or credential entry in the preview. |

**Targeted follow-up.** `7c98f59` passed the nonsecure `agent-sleep-review` rehearsal. Preview `2209714` refused an accessibility-hidden ancestor and retained the unverified warning across a second Stop after dispatch. All 14 instrumented cases passed, including those two checks. The separate `agent-compact` test confirmed actual clipping at 1080×1100, visible Stop, zero edits and clear grants. The display returned to 1080×2400. The host and SDK checks, 20 preview manifest negatives, DEX and signature checks passed again. The launcher-based `agent-ui` passed again on this revision. The 62-second preview timeout was exercised on `7c98f59`.

**Credential-lock result on `2209714`.** After a failed setup attempt, Android reported no configured lock. A bounded random test PIN was then configured inside the disposable guest. During `agent-lock` Android reported a secure device, device lock, keyguard lock and noninteractive screen. Before ordinary expiry, the original enabled approval was gone with its listener removed. The test counted zero target clicks and no outgoing activities. This covers cancellation while locking the synthetic preview only. It does not establish which Android callback caused cancellation, behavior after unlock or the other variants' behavior under a credential lock.

**API 36 cleanup.** The profile was shut down locked without an unlock attempt. Its scratch directory, test identities, logs and signed copies were removed. Only ignored unsigned builds and installed SDK resources remain. No account, mic grant, new download or deployment was needed. Both preview code milestones were pushed to private `origin/main`.

**Reproduce locally.** With the installed tool paths in the environment, run the following from the project root. The build entry point is `build.ps1` at the root. Each full build includes JVM tests. The [preview instructions](../README.md#agent-preview) cover installation, UI tests and the separate display and lock fixtures. Never point these tests at a physical device.

```powershell
.\build.ps1
.\build.ps1 -VoicePreview
.\build.ps1 -AgentPreview
.\tools\sign-emulator.ps1
.\tools\sign-emulator.ps1 -AgentPreview
.\tools\build-instrumentation.ps1
python .\tools\test-emulator-check.py
```

**Current test cycle.** `7b94d0a` was pushed. Setup now expires one minute from the first grant. Both variants passed 24 session and 30 planner tests each, plus voice, Back, AppFunctions and 37 manifest negatives across the two builds. Both signed payloads matched the unsigned builds. Nine Python runner tests passed. The isolated sender and receiver rebuilt with both templates, 36 receiver rejections and 20 manifest negatives. No production destination changed.

On the offline API 36 Google APIs x86_64 revision 7 profile, the initial default build passed 25 safety cases, split, 12 intercepted contracts, setup expiry, plan edits, required stops and the three handoff reviews. The Samsung handler was unavailable. Both Google reviews were stopped before dispatch. A subsequent revision checks protection before reading grant labels and adds a missing-listener case. The final default build at `7b94d0a` passed 26 safety cases, 12 intercepted handoffs and split. A separate sleep-only rehearsal revoked an enabled Maps approval before expiry with zero outgoing activities. Eleven Python tests passed, including rejection of changed window ownership, a different user and absent or repeated ready markers. The preview also passed all 26 safety cases, 12 handoff contracts, split, permission denial, four intercepted voice results and Guide at 160% font scale. The microphone stayed ungranted. The interruption runner landed in `42ac84a`.

Budget changes at `63f7890` passed default split, planning and required-stop tests. On the 1080×1100 display a clipped edit stayed unverified after scrolling. Normal size was restored. The subsequent voice hardening build passed both host suites, signed-content comparisons and targeted preview checks for permission denial, four synthetic returns and all eight budget cases. No microphone access.

**Previous cycle**

The ordinary app code is at `de07834`. The separate test pair landed in `dc30b60`, followed by the interruption and planning tests in `83dce71` and the visible dialog in `95b4005`. All four were pushed to private `origin/main`. The disposable Android 16 profile was stopped and removed with the signed copies and test keys. Installed SDK images and ignored unsigned builds remain local. No deployment, external sign-in or additional download was performed.

| Evidence | Scope and result |
| --- | --- |
| Host | Both ordinary variants passed 21 session and 30 planner cases, voice, Back, AppFunctions and 37 negative manifest checks in total. Signed contents matched. Nine Python harness tests passed. Receiver accepted two fixed drafts and rejected 36 mutations. Signed fixture manifests rejected 20 in-memory changes. |
| Android 16 | Both ordinary builds at `de07834` passed 12 intercepted handoff cases. Preview repeated four synthetic voice results, 20 safety checks and split-screen revocation. The other coverage below is revision-specific. |
| Android 14 | On `b65d37b`, both variants passed 20 safety cases, 12 intercepted contracts and split-screen cancellation. Default passed Calendar return. Preview passed Maps return, microphone denial, four synthetic voice returns and the stale-window, packing, guide, sleep, Back and both 60-second expiry regressions. |
| Actual external effects | Android 14 returned from Calendar and Maps with empty grants. Neither event insertion nor search results were verified. On Android 16, Calendar redirected to Google Play services. The runner withheld input. No sign-in or third-party UI inspection. |
| Isolated cross-app tests | Actual Android 16 delivery, independent field checks and cancellation passed for both templates. The shortened schedule also passed the local budget → review → separate handoff → receiver → cancellation test. No save path exists. |

**Next acceptance decisions**

1. The approved isolated receiver now verifies delivery and cancellation on Android 16. For real Google Calendar acceptance, obtain a supported account-free configuration that stays in the foreground, then repeat `calendar-return` on API 36. Do not sign in or interact with a redirected window.
2. The authorized visible dialog tests focus loss and an attempted contact under a second window. Actual delivery of obscuration flags remains unverified. The credential-lock result applies only to Agent Preview on API 36.
3. Audio tests require an approved offline recognizer, an authorized device and separate microphone permission. Keep provider execution, screen capture and transmission disabled pending a justified task, authorization and independent outcome checks.

**Reproduction.** Use the [offline build](../README.md#build-and-test-offline) and [isolated pair](../README.md#isolated-cross-app-delivery) instructions on an authorized temporary profile. Run `fixture`, `fixture-plan`, `fixture-interrupt`, `fixture-unavailable` and `fixture-dialog` separately. Retain the synthetic controls and account-free settings. For the unresolved Android 16 Calendar case, first confirm an approved configuration change. Repeating the same redirect cannot establish an external outcome.

## Verified milestones

| Commit | Evidence | Limits |
| --- | --- | --- |
| `24bc5e0`, `6f6df77`, `0b48eb2` | Original Kotlin checklist. 13 JVM cases, unsigned APK, build and policy notes. | Owned panel only. |
| `72fbc68` | 13 more JVM cases for planning, exact grants, dispatch, stale state, expiry, recipient changes and ambiguous returns. | Fake clock and gateway. |
| `bb262dd` | 26 JVM cases. Android UI and adapters compiled. Inspected launcher, both activities, DEX and three package declarations. | No Maps search or Calendar save tested. |
| `d40950e` | 29 JVM cases. Added guide read-back, timeout, protection, stale events and no-click checks. Built and inspected APK. | Actual rendering untested. |
| `a306778` | 29 JVM cases plus voice command and lifecycle assertions. Built default and separate microphone preview. | No speech, audio or service was accessed. |
| `89c08bd` | Both APKs built with installed Build Tools 36.0.0 and Platform 35. 5 default and 6 voice negative manifest checks. Added explicit intent read-back. | Android intent code compiled, not executed. Build Tools 36 do not provide Platform 36. |
| `a3a52c5` | 16 session and 16 planner JVM cases plus the voice assertion suite. Both APKs built with Build Tools 35.0.1, Platform 35 and target 36. All 11 negative manifest checks passed. Inspected both DEX files. Only the preview contained VoiceActivity. | The phrase → time limit → approved draft → unverified return scenario uses synthetic input and a fake gateway. |
| `5870f25` | Rebuilt both variants with Platform 36 revision 2 and Build Tools 36.0.0. 32 JVM cases and voice assertions passed. Checked minimum, target and compile SDK values and rejected 8 default and 9 voice manifest mutations. | Unsigned APKs only. |
| `c017407` | Both builds passed the SDK-interface test for predictive Back registration, interrupted gestures and late callbacks. | Fake dispatcher. No Android gesture was generated. |
| `7b7b5a0` | Both builds passed AppFunctions availability tests. Checked the public service and permission constants and manager class in the API 36 JAR. | No live service, provider, or caller eligibility check. |
| `ab4e354` | A regression test reproduced Stop being lost during initial lookup. After the fix both API 36 builds passed 16 session and 20 planner cases, voice assertions, Back and AppFunctions host suites, and 17 negative manifest checks across both APKs. DEX inspection found VoiceActivity only in the preview. | A fake gateway exercised interruption and replay. Actual activity delivery, app behavior and microphone teardown remain untested. |
| `5e8451e` | Verified APK signatures on both disposable test copies and installed them sequentially on one isolated API 35 x86_64 emulator. | No release key, physical device or account. |
| `98cb31f` | Added seven black-box suites. Reproduced enabled Calendar approval with an incomplete preview on a short screen during further testing. | No handoff dispatch in those suites. |
| `dba5657` | Both API 36 builds passed 16 session and 20 planner cases, voice assertions, Back and AppFunctions tests and 17 manifest mutations total. Verified signatures and reinstalled both on API 35. Both rejected clipped reviews. Retested ordinary reviews and packing on the default build and denial on the preview. | Microphone access remained denied. |
| `faccc3c` | Exercised the real Android intent adapter, package focus, Back, result notices and reset of both grants on the default APK. | Offline synthetic requests only. No evidence of an event save or search results. |
| `b319e94` | Added and passed Stop between clicks, wrong-row guide override, landscape recreation, screen sleep and real handoff deadline checks on API 35. | No credential lock or protected screen was opened. |
| `a326ca9` | Both builds passed 16 session and 23 planner cases, voice assertions, Back and AppFunctions host checks and the 17 manifest mutations. Required stops constrain both candidate generation and independent validation. | Host tests do not establish visibility after Android layout. |
| `cacc38c` | A fake panel reproduced Stop being lost during the initial checklist read. After the fix both builds passed 19 session cases, 23 planner cases, voice assertions, SDK interface checks and 17 manifest mutations across both builds. | The interruption inside a synchronous callback was simulated. |
| `ff21d3e` | The Android 16 Back regression passed after the callback change. Rebuilt and signed both variants. Repeated all host tests including started, canceled, committed and stale callback transitions. | API 34 gesture behavior remains open. |
| `5019dc3` | Added Android 16 gesture reversal, service permission, required-stop and clipped local result checks. | One Google APIs x86_64 fixture. |
| `f3b5bc1` | Verified guide outline placement and removal on API 36 and tested refusal of Back on the wrong window. | Calendar left the expected foreground package. The return check stayed blocked. |
| `55abdb3` | A changed package ID initially passed the manifest guard. After hardening, both rebuilds passed 35 negative cases total. Signed and unsigned APK contents matched. | Checks the packaged surface only. |
| `acb8d39` | Fixed interrupted handoff setup on API 34. Both full builds passed 19 session and 23 planner cases, voice assertions, Back and AppFunctions checks and 37 negative manifest checks total. Verified signatures and matching package contents. | Earlier API 35 and 36 results apply to the revisions tested there. |
| `9b2ccf8`, `1025149` | Recorded all 17 API 34 black-box suites across both builds and corrected launcher identity on resume. | External outcomes remained unverified. |
| `7c01e74` | The separate test-only runner exercised eight cases on each API 36 build. Real secure and sensitive flags prevented mutations. | Touch obscuration flags were synthetic. |
| `e2684c8` | Both variants passed 12 Android 16 safety fixtures and the full host suites, including 37 manifest mutations. Reran planning and handoff reviews on the default APK, voice denial and Back gestures on the preview. | Earlier Android versions were tested before this visibility fix. |
| `16abf07` | Both API 36 variants passed five intercepted outgoing intent and return tests. Reconfirmed the account-free Calendar redirect on the default APK. | No field-level verification inside a receiver. |
| `c0f3af5` | Both builds passed six intercepted contracts. Preview passed four synthetic voice results and OS denial. Default passed actual Maps return with fresh grants. | No search or calendar outcome verified. |
| `e788dc9` | Both host builds passed 19 session cases, 26 planner cases, voice, Back, AppFunctions and 37 manifest checks. API 36 preview repeated denial, four synthetic voice results and six intercepted contracts. | Partial interruptions and cleanup exceptions used fakes. No audio. |
| `96decc9` | 21 session and 26 planner cases, voice, platform checks and 37 manifest mutations across both builds. Signed contents matched. Both variants passed 20 safety cases on API 36. Default passed packing, guide and interruption including rotation. | A later test reproduced a retained one-line Calendar review on this revision. |
| `8bff69b` | Both host builds passed 21 session, 26 planner, voice and platform suites and all 37 manifest mutations. Signed contents matched. Both API 36 variants passed 11 handoff contracts. Preview repeated safety and voice results. Default repeated `plan` and `required`. | The real Calendar return remains blocked. |
| `763c34f` | Added the API 36 `large-text` guide and override check tested on the preceding default APK at 160%. | One portrait profile. |
| `c6592dd` | 21 session and 29 planner cases, voice, Back, AppFunctions and 37 manifest checks. Signed contents matched. Both API 36 builds passed 11 intercepted handoffs and refused new packing work in focused multi-window mode. Default repeated Maps return after one incomplete run. | No search result verified. No signed-in receiver. |
| `eae8678` | Both API 36 builds passed the extended split-screen test for an existing approval and a new run. Default repeated all 20 safety cases. | Synthetic local budget approval, one device profile. |
| `5fb28f2` | Both builds passed 21 session and 29 planner cases, the extended voice tests, Back and AppFunctions checks, 37 manifest mutations and signed content comparisons. Preview passed Android 16 denial, synthetic voice results and privacy checks. | No live microphone, service or audio. |
| `b65d37b` | Both builds passed 21 session and 29 planner cases, voice and platform assertions, 37 manifest mutations and signed comparisons. Both API 36 variants passed 12 intercepted handoffs. Default repeated `handoff`, preview repeated `split` and `voice-results`. | New warning and two-stop draft verified at the sender only. |
| `45c3c96` | Four Python checks passed. API 34 accepted current-window input and refused stale input. Preview repeated packing, guide, sleep and real Maps return. The two 62-second waits cleared checklist approval and Maps authority. | The harness checks focus immediately before input. It cannot exclude a focus change inside Android dispatch. |
| `de07834` | Production policy separation. Both builds passed 21 session and 30 planner cases, voice and platform checks, signed content comparison and 37 negative manifest checks. Both passed 12 intercepted handoffs on API 36. Preview also passed four voice results with the isolated pair installed. | Three ordinary destinations unchanged. |
| `dc30b60` | New test-only pair. Independent Java receiver and shared Kotlin sender verified on Android 16. One and two stops passed actual delivery checks, Stop and fresh-grant checks. An unsupported template was refused. | This is not verification in Google or Samsung Calendar. |
| `83dce71` | Android 16 passed `fixture-plan`, `fixture-interrupt`, `fixture-unavailable` and a repeat of `fixture`. Eight Python checks passed. The test receiver returned to its original enabled state. | A real app-to-app test of fixed synthetic data. No saved event or search. |
| `95b4005` | The API 36 dialog interrupted armed approval. The test sender was absent from Android’s touch targets during the attempted tap. Repeated `fixture-plan` with the updated receiver. Nine Python checks passed. Full fixture rebuild matched both tested DEX files and manifests. | No evidence of actual obscuration flags reaching Dayplan. No API 34 or 35 rerun of the test pair. |
| `102321e` baseline | Retested a real Google Calendar draft on API 36 revision 7 using the default APK. Android focused Calendar then Google Play services. The harness withheld Back. | No sign-in, return, field mapping in Calendar or save observed. |

## Emulator evidence

### Android 16 · API 36

**Isolated receiver.** A fresh offline revision 7 profile ran two test-only APKs with separate application IDs. The host receiver accepted two templates and refused 36 field mutations. Sender tests rejected other stops, times, gaps and search. Six Python host tests passed. The first build caught a manifest parser mismatch with the SDK namespace. After correcting it both signed APKs passed the package checks.

The `fixture` suite checked refusal without grants and cancellation before dispatch. It then delivered one 30-minute Coffee draft and one 105-minute Coffee and Study draft across the app boundary. The runner compared the sender’s disclosure with an independently validated title, schedule and epoch times in the receiver. Both returned canceled with an unverified notice and blank grants. A third stop was refused. No actual calendar was queried or modified.

**Visible dialog.** The receiver-only update added a foreground Android dialog gated by a caller permission, without requesting any permissions. The sender and ordinary APKs were unchanged. The dialog interrupted an armed review and cleared grants. A synthetic Water checkbox accepted an unobstructed contact before and after the dialog. With the dialog visible, the same location produced no change. Android's active touch-target report listed the sender for both controls and did not list it during the dialog. The initial parser rejected an indented heading. After correction the complete `fixture-dialog` suite passed at 1080×2400 and 420 dpi. The test makes no claim that an obscuration flag reached Dayplan. No screenshots or overlay permissions were used.

The official Google APIs x86_64 revision 7 image matched the size and checksum in Google's SDK index. The installed emulator 36.1.9 used a temporary account-free profile, 1080×2400 at 420 dpi, with network restrictions for both virtual interfaces, airplane mode enabled, guest Wi-Fi and mobile data off, and no host microphone. The separate local instrumentation APK was approved afterward for this temporary emulator.

**17 black-box suites passed across both variants. One black-box return remains blocked.** Tests were distributed across the two builds with targeted reruns after fixes. This is coverage on one image.

| Variant | Passing suites |
| --- | --- |
| Both | `privacy`, `back-gesture` |
| Default | `packing`, `plan`, `required`, `clipped-plan`, `large-text` |
| Voice preview | `voice`, `guide`, `interrupt`, `outline`, `sleep`, `timeout`, `handoff`, `clipped`, `review-timeout`, `maps-return` |

**Blocked · `calendar-return` on both variants.** Google Calendar took focus after approval, then Google Play services appeared. The runner withheld input on the unexpected window. No account interaction or event save was attempted. A matching recipient launch does not establish a return, field mapping or save. Completing this case needs a Calendar handler that can stay in the foreground without account setup. No alternative receiver is authorized.

**Separate intercepted tests.** The `contracts` instrumentation suite intercepts the outgoing Android Intent at the activity boundary before any receiver starts. Both variants passed six cases on API 36. The fixture compared the exact resolved recipient, URI, title, description, times, timezone and extras with the synthetic Coffee preview. Canceled even with a plausible URI, missing data, overflowing IDs and malformed data all left saves unverified. A well-formed result produced an insertion report only. A Maps return containing an event URI stayed unverified. Every case required fresh grants and observed one launch attempt. These checks cannot establish what a receiving app displayed or saved.

The new truncation fixture failed on `96decc9` with the review still present. After checking Android text layout, both variants passed the expanded 11-case suite on the same API 36 image. Six requests reached the instrumented boundary. Five unsafe reviews were canceled before dispatch. On the preview the 20 safety cases and four synthetic voice returns passed again. No receiving app ran in these fixtures.

A later 12th intercepted fixture added Coffee and Study to the same draft. Both Android 16 variants passed. The adapter sent only the title, description and two epoch timestamps. The zone is shown for review and used to interpret the timestamps. No separate timezone extra is sent. The first Python run failed to parse a new assertion. The corrected runner passed on rerun.

The single-use result update passed 19 session and 26 planner host cases, voice and platform assertions and 37 negative manifest checks across the builds. Targeted Android 16 checks passed the six intercepted contracts on both builds, the actual Maps return on the default APK, and four synthetic voice suggestions and microphone denial on the preview. The real Calendar redirect remains unresolved.

The Maps test observed the expected foreground package and returned via Back. Dayplan labeled the search unverified and required new grants. The separate pre-launch tests confirmed Stop with each installed destination, refusal of unavailable Samsung Calendar and expiration of an armed Maps review.

After moving intent construction before the last permission check, a default APK run focused Maps but did not return within three guarded Back presses. One later, separately guarded Back returned to an unverified notice. The harness now allows Maps two seconds to settle before checking focus again. A fresh run passed with the original three-input limit, an unverified notice and empty grants. Timing remains a possible source of variability. No recipient UI was read.

Default APK checks reproduced a Back press exiting the packing screen during active work. After retaining the callback through release, rapid Back stopped the run on the packing screen. A later Back press during removal review did the same. An idle edge swipe returned to the planner. Reversing a swipe during handoff review showed cancellation before release and fresh grants afterward.

The default planner refused a 30-minute budget requiring Study and preserved the original schedule. At 90 minutes it proposed Study alone, listed both omissions and verified the approved change on the standard screen. A 1080×1300 screen still fit the two-stop Coffee and Walk result. At 1080×1100 the same change stayed unverified, including after scrolling it into view.

Both variants passed the AppFunctions and gesture checks. The voice APK cleared pre-dialog grants on Android microphone denial. Fresh in-app grants could not start listening or return a proposal. Android reported the permission denied. The preview also passed guide advancement, Home and resume, off-target override, Stop between clicks and landscape recreation.

The `outline` test used checkbox positions from the UI tree and checked the middle half of each row’s top stroke inside the guest. It observed white before guidance, green only on Water, then green only on Torch after checking Water, then white on all rows after Stop. Map was already checked. No frames were saved or exported. This checks placement and removal on one layout.

After the API 34 change, a fresh API 36 profile passed `back-gesture`, `guide`, `packing` and `required` on the default variant and `voice`, `back-gesture` and `privacy` on the preview. Both variants passed the initial eight [instrumentation checks](../app/src/androidTest/java/dev/local/packlist/test/SafetyChecks.java). The control changed all three synthetic rows. A secure window or a sensitive non-target row blocked initial admission and interrupted an admitted run. A hidden Stop blocked admission. Synthetic full and partial obscuration flags cleared pre-run grants. No screenshots or other apps were involved in instrumentation.

A follow-up test reproduced admission with a transparent Stop button. The updated visibility check rejects transparent or sensitive ancestors as well as missing or clipped controls. After rebuilding, both API 36 variants passed all 12 instrumentation cases. The additional cases covered a transparent Stop, a transparent parent bar, a displaced Stop outside the viewport and a sensitive Stop. Normal approval, schedule verification and canceled handoffs still passed on the default build. These are targeted retests. The full API 34 and 35 matrices were not repeated after this change.

The expanded safety suite adds eight cases for an inert or mislabeled Stop, a transparent, displaced or renamed packing target, a newly sensitive row during removal review and changes to the row or approval label in the same UI turn as a press. One positive control packs three rows. The other 19 cases require zero agent mutations and cleared grants.

The API 36 profiles were stopped and removed. Their test packages, temporary identities, ADB keys, guest data, logs and download archive were removed from the project scratch area. The SDK images and unsigned project builds remain local.

### Android 15 · API 35

The existing API 35 Google Play image ran with temporary offline data and no host microphone. The registered AVD's data directory was missing, so the emulator ran directly from the installed image. Both test APKs used the same package and test identity. [UI tests](../tools/emulator-check.py) read synthetic Dayplan controls and the Android permission denial button in memory.

All 13 suites passed across the two variants during this iteration. After the code changes both builds ran the host suites again and both passed the clipped review regression. Targeted emulator retests are listed above. This was not a full run of every suite on each variant. The temporary emulator was shut down and the project scratch directory, signed copies and test key removed.

| Suite | Observed result |
| --- | --- |
| `packing`, `timeout` | Missing or partial consent caused no changes. Stop, a row touch and Back interrupted before the scheduled click. Pack preserved a manual check. Approving one removal left the other two items checked. Waiting 62 seconds expired approval. |
| `guide` | Manual steps skipped a checked item. Returning from Home showed the same three checkmarks, cleared grants and no pending removal. Outline pixels were not inspected. |
| `interrupt` | Stop between clicks preserved Water alone. An off-target tap ended guidance without checking Torch. Rotation during removal dropped transient state, left Stop available in landscape and restored portrait without approval. |
| `sleep` | Android reported sleep during packing. After wake, the unattended run had stopped, no row changed and grants were cleared. This did not test a credential-protected lock. |
| `plan`, `privacy` | Both variants rejected missing grants, preserved the plan on Stop, displayed the omission and verified the shorter schedule after approval. The local capability check showed no microphone grant and closed on Stop. |
| `handoff` | Samsung Calendar was unavailable. Google Calendar and Maps resolved on this image. Stop canceled each review before launch. |
| `review-timeout` | Waited 62 seconds with Maps approval enabled. Dayplan removed approval, showed expiry and required both grants again. |
| `maps-return`, `calendar-return` | Separate offline tests approved a synthetic coffee shop query and a Coffee calendar draft. Android focused the matching package each time. After Back, Dayplan reported an unverified outcome and both grants were blank on the next review. No external UI tree, login, save or search result was inspected. |
| `voice` | Android microphone permission denied, including the repeated prompt. Dayplan reported denial and cleared both pre-dialog grants. New in-app grants alone failed to start listening or create a proposal. No microphone or recognition service test with granted access. |
| `clipped` | Reproduced enabled approval at 1080×1300 and 420 dpi. The updated preview canceled the review before offering approval. This conservative rule may prevent handoffs on small screens or with larger fonts. |

### Android 14 · API 34

**17 suites passed across both variants**, including targeted reruns after the Back change and launcher test fix. The initial planner tests ran before the Back change. Each suite used synthetic data.

The separately approved Google APIs x86_64 revision 14 image matched Google’s published size and checksum. A fresh offline profile used the same display and radio settings as the API 36 test. The original signed default APK passed the local capability check, packing, time-budget review and required-stop cases. The capability check reported the Android 16 minimum and left AppFunctions disabled.

An interrupted edge gesture left the original pre-approval handoff screen open. The revised builds explicitly opt into Android Back callbacks and clear pre-approval grants on a canceled touch stream. With standard system settings, the revised default APK stopped the review before finger release. Reversing the swipe did not restore authority. An idle swipe navigated normally. This checks the observed outcome without attributing it to a specific OS callback.

On API 34, independent tests must start with the launcher action and category to return to the same task after Home. Using a different intent produced a new planner and invalidated that check. With matching launcher semantics the packing state survived and the pending approval was cleared. The revised default APK also passed Stop between clicks, off-target override, rotation and the in-guest guide outline check.

The rebuilt voice preview passed microphone denial, privacy, Back gestures, sleep interruption, handoff checks, both clipped layouts and both 60-second deadlines. Samsung Calendar was unavailable. Google Maps and Calendar each took focus and returned after Back. Dayplan reported both outcomes unverified and required fresh grants. No account, actual search result or saved event was inspected.

The temporary API 34 profile was shut down and removed along with its local ADB keys and download archive. The verified SDK image remains installed.

Targeted repeat on `b65d37b` using a fresh revision 14 profile and the signed copies from API 36. The default passed 20 synthetic safety cases, 12 intercepted handoffs and the split-screen transition. The privacy and Back-gesture checks passed. A real, offline Calendar handoff took focus and returned after guarded Back. Dayplan displayed the unverified notice and required fresh grants. No event, receiver fields or account state was inspected. This does not resolve the Android 16 redirect.

The preview on the same API 34 profile passed 20 safety cases, 12 intercepted handoffs, the split-screen transition, four intercepted voice results and OS permission denial. The microphone stayed ungranted. Tests on both variants used the Google APIs x86_64 revision 14 image with a 1080×2400 portrait display at 420 dpi. No API 35 rerun of these changes has been performed.

## Next evidence needed

1. **Runtime acceptance.** API 34, 35 and 36 images are installed. The [test matrix](scope.md#runtime-test-matrix) includes checks requiring separate audio authorization or additional fixtures for a real overlay or lock coverage outside the tested preview. Do not use real accounts.
2. **Beyond local execution.** A live model, screen stream or partner integration needs an authorized provider, scoped data policy and a task that justifies it. No such connection is configured. No permission to transmit screen or audio data has been assumed.

## Phase 1 · Local planning and scoped actions

- [x] Package Assistant with a distinct owner and no permissions. Verify three synthetic workflows through six exact local results on API 36. Reject invalid entries and a tied comparison, and clear manually entered values on Stop.
- [x] Verify that a completed custom comparison clears on API 36 without further user input. Test the exact expiry boundary independently on the host.
- [x] Enter a custom UTC time block, refuse an impossible date, verify both dates and times across midnight and clear on Stop. Check partial and armed review timeouts separately on API 36.
- [x] Distinguish a blocked handoff, a normal launch call and uncertainty during dispatch. Prove replay refusal with a fake gateway. Exercise the separate sender and receiver with an unavailable destination, interruption and revoked approvals.
- [ ] Demonstrate each integrated workflow with a real local model, eligible live input, manual alternative, spoken clarification, approved action and independent read-back where supported. Record each missing capability separately.

- [x] Repeat the two-screen approval, interruption and read-back checks on API 36. Reject the tested source change before dispatch. Report either altered destination field as unverified with no retry.
- [x] In host simulations, revoke safety during the final read of each approved operation. Require an unverified result and no effect from a replayed frame, approval or expiry.
- [x] On API 36, expire partial consent before summary review, refuse the later app grant alone and require two fresh selections. Confirm Stop prevents navigation after fresh setup.
- [x] On API 34, test partial setup expiry and interrupt two selected grants with Stop and Home before navigation review. Require both grants cleared and a refused review until fresh consent.
- [x] On the new offline API 36 profile, repeat the exact pre-approval disclosure checks and both Home paths. Require the original preview window on return.
- [x] Force a cold start of the preview on API 36 during each armed review. Require a new process and window without prior checklist state, grants or approval. Confirm immediate review fails.
- [x] Repeat both forced cold starts on API 34. Require independent evidence of process and window turnover plus an exact, grant-free checklist and refusal before fresh consent.
- [x] On API 36, separately resume the original task after background process termination. Require the original activity record in a new process and window. Reject restored checklist state, grants, approval and reuse of verification.
- [x] On API 34, resume the original task after process termination both during review and from a verified summary. Require a new process and window, no previous result or grants and refusal without fresh setup.
- [x] Repeat the seven label regressions and two-screen launcher checks on an authorized offline API 34 profile. The same refusals, unverified results and grant-free return were observed as on API 36. The stricter pre-approval driver passed a targeted `agent-trip` repeat on API 34.

- [x] Build an opt-in, permission-free source set with a non-exported review activity. Require one approval for one known widget click. Verify original row identities and exactly one expected change. Reject missing, duplicate, clipped, inaccessible or changed targets, stale approvals and replay. Clear grants on interruption and never retry an uncertain dispatch.
- [x] Repeat the original one-click approval and refusal cases on API 34, including timeout and clipped-screen refusal.
- [x] For a separately approved navigation, require a verified checklist, fresh grants and a one-use ticket. Verify the new local destination and both displayed values after layout. Test controlled mismatches and interruptions with zero retries.

- [x] Expire even a partial grant pair 60 seconds after the first click. Require attached, labeled and responsive controls, reject checked state alone and consume both choices on a setup attempt. On API 36 verify that setup expires before lookup and only fresh selections can arm review.

- [x] Preserve the original packing session. Re-read the owned widget tree after each click, verify exactly one expected change and halt on mismatch.
- [x] Discard observations interrupted by Stop, protection changes or expiry. Refuse nested approvals before and during a click. Reproduce cancellation inside the initial read with a fake panel and verify no work resumes.
- [x] Generate a timed plan from one to five ordered stops. Reject duplicate stops, invalid buffers, overnight plans and ambiguous local time changes.
- [x] Show a single destination, package and outbound fields. Require fresh consent, one exact allowlist grant and a separate approval. Re-resolve the component and installation identity. Never fall back to an implicit chooser.
- [x] Separate the ordinary destination catalog and handler policy at compile time. Both ordinary variants passed 21 session and 30 planner cases, voice and platform assertions and 37 manifest checks across both builds. Confirm the three original packages and reject isolated fixture IDs or additional DEX files. Both signed copies matched the verified APK contents.
- [x] Invalidate lookups interrupted by Stop. Consume approval before rechecking the target to prevent callback replay. Reject unprintable recipient names and invalid installation metadata.
- [x] Build the exact Android message before the final gate. Discard it on Stop, expired authority, a changed clock, protection, a missing review or an exception. Three host cases inject changes during staging and the final visibility check. The operation is neither cached nor retried.
- [x] Do not infer a saved event or successful search from launch. Recognize only a matching calendar result shape as an app report. Never retry or perform a follow-up based on it.
- [x] Compare the actual Android outbound objects with the preview and inject synthetic results without opening an external activity. Assert one dispatch, no follow-up and fresh grants in both variants.
- [x] Deliver two exact synthetic drafts to an independently compiled signature-protected test receiver. Compare its field read-back with the sender preview, cancel, require an unverified notice and fresh grants, and reject a non-template request.
- [x] Repeat with Back, receiver process termination and receiver recreation. Revoke pending authority on return. Refuse delivery when the test receiver becomes unavailable after review, then require fresh grants after restoration.
- [x] Keep Study in a 120-minute budget for Coffee, Study and Walk. Stop preserves the original schedule. A fresh approved edit and local read-back produce a two-stop plan. Require new handoff consent and approval, compare fields in the receiver and verify that canceling leaves the local schedule intact.
- [x] Disclose sign-in, synchronization and retry risks on the draft itself. Independently check the two-stop Android draft title, both schedule lines, the 15-minute gap, the 105-minute duration and the unverified nature of an insertion report.
- [x] Consume a result code before reading its payload, isolate voice suggestions from external receipts, reject stale codes after Stop or recreation and fail closed on exhaustion. Reject Calendar IDs beyond the signed 64-bit range.
- [x] Exercise local execution, Stop, override, expiry and handoff cancellation on the existing API 35 image with synthetic data.
- [x] Refuse approval if the full recipient and payload do not fit. Recheck before enabling approval, during review and on the final tap. Test both a clipped Calendar preview and ordinary Calendar and Maps previews.
- [x] Require the exact visible approval label and complete laid-out text on both budget and handoff reviews. Exercise truncation, explicit clipping, a changed action, a sensitive recipient and a secure window on the intercepted Calendar path. All five must end review with zero dispatches.
- [x] Verify the two installed Google recipients take focus after explicit approval on API 35. Check unverified return and no reused authority. Field mapping in the receiver and actual outcomes remain open.
- [x] Exercise interruption, screen sleep, rotation, missing handlers and both 60-second expiry paths on API 36. The 1080×1300 Calendar test refused clipped approval.
- [x] Repeat local consent, cancellation, planning, rotation, guide, deadline and handoff return checks on API 34.
- [x] On Android 16 exercise both variants with real secure-window and accessibility sensitivity flags before and during packing. Verify hidden, transparent, clipped and sensitive Stop refusal and both obscured touch flags in-process.
- [x] Recheck pending removal against the whole list, reject altered labels and require a fully visible target before a click. Two additional host cases exercise changes and new protection during review. Both Android 16 variants passed the 20-case safety suite. The default also passed targeted `packing`, `guide` and `interrupt` regressions including rotation.
- [x] On Android 16 open a labeled dialog over an armed synthetic review. Require approval and grant revocation. Confirm the same uncovered checkbox responds before and after the dialog and remains unchanged while the dialog is present.
- [x] Lock the disposable API 36 profile during an enabled Agent Preview review and confirm revocation before expiry without clicking the target. Shut down while locked.
- [ ] Prove actual receipt of Android obscuration flags on an authorized fixture. The tested Android 16 window did not list the sender as a touch target.
- [ ] Validate actual Calendar or Maps outcomes independently. An account-free Android 16 Calendar handler that stays in the foreground is still needed.
- [x] Compile both APKs against Platform 36 revision 2 with Build Tools 36.0.0. Inspect the packaged compile, target and minimum levels. The APKs report 36, 36 and 34 respectively.
- [x] Rechecked the linked Play target API and AccessibilityService rules and Android calendar intent guidance on 2026-12-26. API 36 is targeted and no AccessibilityService is present. This is a documentation check only.
- [ ] Reassess distribution policy and the final package, disclosures and data handling before any release. No release is authorized.
- [x] Validate local time-budget proposals independently. Reject unknown keys, refusals, incomplete proposals, stale schedules, reordering, duplicates, unselected stops and over-budget results. Read back the local schedule after approval.
- [x] Preserve user-selected required stops in visit order. Reject dropped requirements and do not apply an impossible budget. JVM coverage includes the 31 nonempty required sets for a five-stop plan, exact minimums and budgets one minute short.
- [x] Invalidate setup grants when a required stop changes. Verify the selection against original control labels and click state, including unselected sensitive options. Refuse a changed budget label at selection or final approval. The API 36 default APK passed the eight-case `budget` suite including one applied, verified change and seven refusals with no external launch.
- [x] On API 36, exercise required-stop review, refusal and approval. Verify that clipped local results stay unverified and visible schedules pass read-back after layout.
- [ ] Evaluate any future model adapter with the same tests plus provider-specific malformed and error responses. There is no model client. No model is authorized to execute a request or extend the allowlist. Live evaluation needs provider and data authorization.

## Phase 2 · Observation and voice

- [x] Simulate separate grants for two owned offers. Invalidate the exact proposal on changes to either offer, including changes during read-back. Require a new selection and approval before a replacement can be used.
- [ ] Connect an eligible owned UI source with trustworthy revisions. Verify both source identities, observation times and displayed fields on Android. Demonstrate visible Stop, immediate revocation and expiry with no further reads. Any external source requires separate authorization and identity checks.

- [x] Use a host-only command corpus covering exact English phrases, polite forms and unsafe suffixes. Reject stale or changed sources, altered suggestions and attempts to authorize actions.
- [ ] Validate actual classifier quality on separate held-out requests. Qualify push-to-talk, conversational turns, interruption and offline speech output independently. Require measured latency, resource use and interruption evidence on approved hardware.

- [x] Check the active listening session before reading partial or final speech payloads. Host tests count zero reads for premature, expired, unsafe, stopped and superseded results. A malformed callback fails closed. The preview rejects non-ASCII partials, including hidden separators. No live recognizer was exercised.

- [x] Observe only a consented owned panel. Bound observation time, discard duplicates and stale events, clear transient state on Stop or surface loss. Guide checks current row state on manual events and every 300 ms. No recording or screen stream.
- [x] Exercise interruption and command validation with synthetic input. No command can approve an action. The optional voice build checks for installed on-device US English and separate OS and session grants.
- [x] Exercise Android permission denial on API 34, 35 and 36 emulators. Reject listening and keep the plan unchanged.
- [x] Run synthetic private voice activity results on API 36. A canceled response, duplicates and invalid IDs cannot edit the plan. A valid suggestion grants no handoff authority.
- [x] Interrupt on stop words within partial alternatives. Fail closed on malformed partials, safety probe failure, deadline crossing or cleanup exceptions. Host tests exercise these paths with fakes. Android service behavior remains untested.
- [x] Start the 12-second deadline before the first voice safety probe. Recheck authority after setup and cleanup. Reject Stop inside either step, unavailable protection checks, expiration, duplicate callbacks and cleanup failure. Synthetic host callbacks only.
- [ ] Establish trust in the device recognition service, verify its offline operation, microphone teardown and interruption on an authorized test device.
- [x] Evaluate need for visual fallback. Owned widgets are directly observable. Map results and calendar saves belong to the destination app. A screenshot is unnecessary for the current local tasks and would expand exposure without providing trusted verification.
- [ ] For a future task with a demonstrated visual gap, require separate capture consent, least scope, revocation, foreground disclosure, bounded queues and no frames after Stop. No approval for a backend, transmission or external account.

## Phase 3 · Guide and hardening

- [x] Reject an approval that is hidden from accessibility or has conflicting visible and accessibility labels. Check the grant at selection, the live source and Stop at review and both the displayed values and return control at read-back. Verify no extra target clicks or app launches in all seven API 36 cases.

- [x] On API 34 interrupt a verified checklist’s summary review by launching the preview’s own launcher in an adjacent task. Confirm Android reports focused multi-window mode. The original approval must be hidden, have no listener and reject replay. Stop remains visible and entry cannot trigger a new launch.

- [x] Implement a highlight in an owned view without synthesizing clicks. Advance only on matching user changes. Exit on ambiguity or override.
- [x] Cancel active work on predictive Back callbacks and interrupted touch streams. Host tests cover dispatcher registration, commit, cancellation, stale callbacks and release.
- [x] Verify cancellation before releasing a Back gesture on Android 16, including reversal and idle navigation.
- [x] Repeat gesture interruption, reversal and idle navigation checks on Android 14.
- [x] Verify outline placement and removal, touch routing and Stop availability on API 34 and 36 emulators. Physical displays remain untested.
- [x] At 160% system font scale on the default API 36 APK (`8bff69b`), verify that Guide starts, the first manual check advances to Map, Stop leaves only Water checked and both grants clear. The temporary profile’s scale was restored. This test checks the UI tree, not outline pixels.
- [x] On Android 16, open only Dayplan activities side by side. Check focus and actual multi-window mode before and after the first action deadline, refusal at admission, cleared grants and zero mutations.
- [x] Enter split screen during active budget review. On both API 36 variants the original approval was visible and armed before entry. It was hidden with its listener removed afterwards. The test retained a reference only to that owned button.
- [x] Bind emulator tap coordinates to a single observed window. Four Python host checks passed. On Android 14 preview, `stale-window` rejected an old planner tap on the packing screen and accepted a fresh tap there. `back-gesture` passed with the focus checks. These guards are test code only and cannot make Android focus changes atomic.
- [ ] Evaluate additional physical display configurations on separately authorized devices.
- [x] Audit packaged permissions, components and visibility on every full build. Check app ID, visible label and per-element attributes. Reject changes to backup, cleartext traffic, export status, task handling, lock-screen display and Back configuration. Verify 18 negative cases for the ordinary APK and 19 for the microphone preview.

## Phase 4 · Optional integrations

- [x] Keep the disclosure simulation offline. Check that only prices or only weights are offered, with the exact task code. Require fresh review, reject unrelated workflows and discard stale or invalid replies.
- [ ] Review and approve a specific runtime, model and dependencies before installation. Establish a separate network boundary and explicit destination review before any optional cloud request. Preserve offline operation on denial.

- [x] Evaluate a local constrained command route. Only preset stop names joined by “then” produce an editable plan. The launch review is separate.
- [x] Add an on-demand local check for Android version, AppFunctions service presence and Dayplan’s own permission. Verify the public service and permission constants against Platform 36. Fail closed on unsupported versions, lookup failures or missing access.
- [x] Compare the service check with Android on API 36. Both reported a service. Dayplan correctly reported no permission and kept invocation disabled.
- [ ] Establish real caller eligibility, an approved provider and a verifiable result contract before considering AppFunctions calls. No provider is queried or invoked by the current check.

## Constraints

Local PowerShell, JDK 21, Kotlin 1.9.24, SDK Platforms 35 and 36 and Build Tools 36.0.0 are present. Platform 36 and the API 36 and 34 emulator images were approved separately. Ask before downloads or other installations. Test only the explicitly approved APKs and fixtures on each disposable emulator. Earlier approvals for ordinary Dayplan, voice, the sender and receiver pair, a visible dialog or a lock test do not carry over to a fresh Agent Preview profile. External account access is limited to the authorized private repository. The default app has no network, microphone, calendar, location, accessibility or system overlay permission. Retain no raw observations, external response payloads or action history on disk.

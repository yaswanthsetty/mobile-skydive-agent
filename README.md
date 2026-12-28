# Dayplan · Mobile Skydive Agent

An Android-first Kotlin prototype. Dayplan turns selected activities into an itinerary and prepares one user-approved app action at a time. The original packing exercise remains available. No Skydive parity, Play approval or device compatibility is claimed.

See [the progress record and acceptance backlog](docs/progress.md), [platform checks](docs/scope.md) and [working instructions for coding agents](AGENTS.md).

## Local Assistant

The [integrated assistant plan](docs/assistant-plan.md) starts with a separate offline APK, `dev.local.assistant`. Build it using `./build.ps1 -Assistant` with the [offline prerequisites](#build-and-test-offline). Its manifest has a launcher and one private review activity, no permissions and no package queries.

Choose **Compare my two laptops** to enter each weight in grams (1–50,000) and each price in whole US dollars (1–100,000). Use **Next** to move through the four values. **Erase** removes one digit or clears an invalid value. Choose **Lighter** or **Cheaper**. Missing or invalid entries and ties in the selected measure block the proposal. No text keyboard, paste, storage or other app is involved.

Choose **Plan a time block** to draft **Focus time** or a **Break**. Enter eight digits for the date (`YYYYMMDD`), four for the UTC start (`HHMM`, 24-hour clock) and 1–480 minutes. Press **Next** between fields. For example, `20280229`, `2345` and `30` end at 00:15 UTC on March 1. Both dates must fall in 2000–2099. The draft uses UTC even if the phone has a different time zone. It accepts past dates and never opens Calendar or sets an alarm.

Stop or focus loss clears custom input and drafts. A five-minute timer starts at the first keypad action. Editing and approval do not extend it. The timer also applies to the verified local draft. This is an in-memory UI limit and does not guarantee secure deletion. See [progress](docs/progress.md) for the scope of tests.

Alternatively, choose one of six sample requests. Review the event time, compare two sample laptops, or choose a reply and a follow-up time from the examples. Grant consent for one draft and allow only Local Assistant. Choose **Review local draft** within 60 seconds of the first selection. Read the exact draft, then approve once within the next 60 seconds. Stop, Back, an intervening touch, an unsafe window or loss of focus cancels the review.

**Verified local draft** means the app checked the actual result label after layout. Stop clears the result and grants. The sample inputs and proposed text remain visible for another review. Nothing is saved, sent, scheduled or purchased. This increment uses deterministic Kotlin rules. It has no connected AI model, microphone, capture, network, external handoff or access to other apps.

The [request interpreter](app/src/assistant/kotlin/dev/local/assistant/core/RequestInterpreter.kt) has a host-tested English grammar for one local proposal at a time. For example, “compare these laptops” needs a criterion and “choose the cheaper one” selects price. The [synthetic corpus](app/src/assistantTest/kotlin/dev/local/assistant/RequestTest.kt) checks the rules and a simulated response. These phrases have no live input path yet. An interpreted request never grants permission to act.

[OfferReview](app/src/assistant/kotlin/dev/local/assistant/core/OfferReview.kt) tests how to compare two changing, separately approved sources. Its host fixtures supply typed prices and weights. Replacing either source cancels the review even when the numbers match. The visible keypad remains manual. No Android provider, screen reader or capture is connected.

For separately authorized disposable API 36 emulator work, `./tools/sign-emulator.ps1 -Assistant` signs only this APK using a separate disposable key. After authorized installation, set `$serial` and `$profile` as described in [offline emulator checks](#offline-emulator-checks). Keep the signed APK for identity checks and run each suite separately.

```powershell
python ./tools/test-emulator-check.py
python ./tools/emulator-check.py --serial $serial --profile "$profile" assistant
python ./tools/emulator-check.py --serial $serial --profile "$profile" assistant-block
python ./tools/emulator-check.py --serial $serial --profile "$profile" assistant-block-interrupt
python ./tools/emulator-check.py --serial $serial --profile "$profile" assistant-grant-timeout
python ./tools/emulator-check.py --serial $serial --profile "$profile" assistant-timeout
python ./tools/emulator-check.py --serial $serial --profile "$profile" assistant-interrupt
python ./tools/emulator-check.py --serial $serial --profile "$profile" assistant-compare
python ./tools/emulator-check.py --serial $serial --profile "$profile" assistant-retention
```

## Agent Preview

This opt-in APK replaces the other test variants on the same disposable emulator. It has a separate launcher and a non-exported review screen. It cannot open Calendar or Maps, listen, capture the display, send data or automate another app. The [gap analysis](docs/scope.md#agent-preview-gap-analysis) compares the report, ordinary Dayplan, the preview and remaining work.

1. Choose **Enter preview**. Start with both sample rows unchecked. Select the one-review consent and the Dayplan-only grant. Select **Review one click** within one minute of the first selection.
2. Read the proposed change. **Approve · Check Day pass** authorizes one click within the 60-second review. Stop, Back or a touch elsewhere cancels. The first interrupting touch is consumed.
3. **Verified** means the same two widgets were read at the next pre-draw with only Day pass newly checked. **Unverified** means a click may have occurred. Check the rows manually. Dayplan never retries. A stopped review gives no authority for another attempt.
4. After a verified click, review the exact destination and fields. Give both grants again and choose **Review trip summary**. **Approve · Open trip summary** authorizes one transition within this same activity. The first click cannot open it. Stop, Back, outside touch or expiry cancels the review.
5. **Verified · Trip summary matches** means Dayplan read the new screen after layout and found **Day pass · Ready** and **Travel bag · Still needed**, in order. An unexpected, clipped or protected result stays unverified. **Back to checklist** returns manually with no grants. Editing a row invalidates the verified checklist even if the edit is undone.

The preview requires all controls and labels to fit. Use the standard offline portrait fixture below. A manual change clears pending grants. To repeat the example after success, uncheck Day pass manually and give fresh grants.

Use the existing [offline prerequisites](#build-and-test-offline). The build switch cannot be combined with `-VoicePreview`. The root build script produces `build/agent-preview-unsigned.apk` and checks the compiled manifest and DEX. Signing creates a disposable emulator copy. Run installation commands only on an explicitly approved, isolated profile after verifying its serial and path.

```powershell
.\build.ps1 -AgentPreview
.\tools\sign-emulator.ps1 -AgentPreview
.\tools\build-instrumentation.ps1
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
& $adb -s $serial install -r --no-streaming .\build\emulator-check\agent-preview-emulator.apk
& $adb -s $serial install -t -r --no-streaming .\build\emulator-check\safety-tests.apk
python .\tools\emulator-check.py --serial $serial --profile "$profile" agent
python .\tools\emulator-check.py --serial $serial --profile "$profile" agent-ui
python .\tools\emulator-check.py --serial $serial --profile "$profile" agent-timeout
python .\tools\emulator-check.py --serial $serial --profile "$profile" agent-summary
python .\tools\emulator-check.py --serial $serial --profile "$profile" agent-labels
python .\tools\emulator-check.py --serial $serial --profile "$profile" agent-trip
python .\tools\emulator-check.py --serial $serial --profile "$profile" agent-trip-grant-timeout
python .\tools\emulator-check.py --serial $serial --profile "$profile" agent-trip-grant-interrupt
python .\tools\emulator-check.py --serial $serial --profile "$profile" agent-trip-timeout
python .\tools\emulator-check.py --serial $serial --profile "$profile" agent-trip-interrupt
python .\tools\emulator-check.py --serial $serial --profile "$profile" agent-trip-restart
python .\tools\emulator-check.py --serial $serial --profile "$profile" agent-trip-recreate
python .\tools\emulator-check.py --serial $serial --profile "$profile" agent-summary-recreate
python .\tools\emulator-check.py --serial $serial --profile "$profile" agent-split
```

The `agent`, `agent-summary`, `agent-labels` and `agent-split` suites above use instrumentation. The other listed suites exercise the launcher and visible controls using the synthetic app tree. The runner compares the installed preview to the local signed APK. The separately authorized `agent-sleep-review` and `agent-lock` suites use the same restrictions as the [interruption tests](#offline-emulator-checks) and require `--account-free`. They monitor the Day pass click count and use no screen dump.

Each deadline test waits 62 seconds. `agent-timeout` and `agent-trip-timeout` wait during the click and navigation reviews respectively. `agent-trip-grant-timeout` waits after selecting only consent for the second action. It checks that the late app grant alone cannot start review, then selects both grants again and uses Stop before navigation.

The `agent-trip` check compares the visible labels, control states, field order and original window identity against the expected local summary. Before filtering by text, the launcher tests reject unexpected owners, separate content descriptions, long presses and unlabeled clickable or checkable nodes. They compare focus before and after each tree read. The instrumentation driver requires a single expected summary followed by a single success code.

Every preview tree read requires a single enabled, clickable Stop button. The idle checklist check compares the disclosure, status, row states and cleared grants before setup and after interruption. A “Stopped” message cannot stand in for Stop. Before each preview approval, the driver independently compares the disclosure, destination, source values, deadline and button states. Preview taps require exact labels. The shared test driver rejects malformed or negative tap bounds. These checks run in the test harness and grant no additional app capabilities.

The `agent-trip-interrupt` check requires a disposable emulator locked to portrait. It checks for `wm user-rotation` reporting `lock 0` before launch and again before Home. It sends Home during review, resumes the existing task and verifies empty grants. It then rotates during a fresh review and restores portrait. Rotation must discard the in-memory checklist verification.

`agent-trip-grant-interrupt` tests the earlier setup stage. It confirms both grants are selected, interrupts with Stop or Home, then checks that neither grant survives and an immediate review request fails. Both Home suites expect the stock Google APIs fixture launcher (`com.google.android.apps.nexuslauncher`) for user 0. The driver checks only focus metadata while away from Dayplan. It stops on missing, ambiguous or unexpected focus and rechecks the test target before returning.

The preview driver requires user 0. Before requesting each UI tree it checks for the exact preview launcher during entry or the internal review activity during the flow. After Home it requires the original review window before reading the tree. A second focus check rejects a change during observation. These checks cannot make focus and observation atomic.

`agent-trip-restart` uses the same force-stop and launch command as the other launcher tests. It interrupts the first approval and then a separately armed summary approval. Each restart requires one new preview process and a different review window. The checklist must be empty, approval and grants absent, and an immediate review request must fail. The test leaves app storage intact. It does not exercise Android restoring a task after low-memory eviction.

`agent-trip-recreate` checks task restoration separately. It sends Home during an armed summary review, rechecks the test target and launcher, and asks Android to terminate only the disposable background preview process for user 0. It resumes without force-stop or task clearing. It requires the same task and activity record in a new process and window, then checks the empty checklist and rejection of review without fresh grants. Missing or ambiguous identity evidence fails the test. This controlled process exit cannot establish how often Android would reclaim memory on a physical device.

`agent-summary-recreate` first approves navigation and checks both displayed values. It then repeats the background process test from the read-only summary. The restored task must show the empty checklist with Stop and no approval, grant or leftover result. This checks visible state only. It does not inspect Android's task snapshots or storage.

Keep the signed test runner in `build/emulator-check/safety-tests.apk` until testing ends. Before instrumentation starts, the Python driver checks the installed runner's base APK against that file, its test-only flag and its registration for Dayplan. A missing or mismatched copy stops the test.

Run `agent-split` from full screen with the standard portrait fixture. Instrumentation opens the preview’s own launcher alongside an enabled summary approval. It requires a focused multi-window launcher, a revoked original approval and zero further launches when pressing **Enter preview**. A device that ignores the adjacent launch request cannot pass this check.

Run `agent-labels` to exercise seven synthetic accessibility changes. Preview controls use visible text as their label. A separate Android content description could announce a different action or result. This preview rejects those overrides, including one applied to a grant only during selection. It also refuses a hidden approval. These are widget checks. They do not exercise a screen reader.

On the separate 1080×1100 portrait fixture, run `agent-compact` with the same instrumentation APK. The runner checks that the review button is clipped with Stop visible, exercises setup programmatically, then checks for an unchanged list and cleared grants. This is a refusal test. It does not demonstrate usability at that size.

Restore the original display size and rotation policy afterward. On the API 34 emulator, resetting the size also released the portrait lock. Check `wm user-rotation` before running `agent-trip-interrupt`. Only on the authorized test profile, restore `wm user-rotation lock 0` if needed.

## Plan an outing

For each run, select both grants and begin within **60 seconds of the first selection**. This applies to local suggestions, app handoffs, packing and the voice preview. You can scroll between the boxes. Each label must be fully visible when selected. If setup expires, reselect both grants. A review has its own deadline and requires separate approval.

1. Set a date, start time and the minutes between stops. Pick up to five activities in order. For example, Coffee at 09:00 followed by Study with a 15-minute gap produces 09:00–09:30 and 09:45–10:45. Durations are fixed estimates. No traffic, location or calendar data is read.
2. Choose **Review app options**. Select one Maps search or a calendar draft for the whole plan. Calendar needs a future start. Adjust the plan with **Undo** or edit the time.
3. Review the exact recipient package and fields. Consent and allow only that app for one run. **Check app and review** resolves the recipient locally. If the final recipient and data cannot fit together on screen, Dayplan cancels. The separate **Open** action authorizes one explicit handoff within 60 seconds. Stop or touch elsewhere to cancel while armed.
4. Google Maps receives one preset category such as “libraries”. Google Calendar or Samsung Calendar receives a title, description and start/end times. The receiving app controls its own location, history and sync behavior. Verify details there and decide whether to save. Dayplan does not inspect the other app.
5. **Stopped** before launch means the handoff was blocked. **Launch requested** means Android's launch call returned. If the call throws or is interrupted, Dayplan reports **Handoff unverified**. Check the named app before trying again to avoid duplicates.
6. On return, a successful Android result with a matching calendar event URI is an insertion report only. No field-level read-back is available. Other outcomes remain unverified. There is no background automation or automatic next action.

Only the three named packages are eligible. The adapter checks for an exported matching activity, a factory or Play-installed app and a single signer. It compares component, UID, update time and signer across approval. These checks do not attest publisher identity. Unsupported apps and unresolved or changed handlers fail closed. No chooser or browser fallback.

The allowlist covers Dayplan’s own dispatch. A recipient can open another app after taking control. On the account-free Android 16 emulator, Calendar transferred focus to Google Play services. Dayplan cannot control that transition. The draft preview warns about possible sign-in, sync and duplicate events. No sign-in is required for local planning. Leave unexpected screens and check the outcome before retrying.

Plans and grants are transient. Recreation can lose the plan. The package identifier and APK filename retain their original names for continuity. Only the next unused Android result code is included in Dayplan’s saved state. Each result is consumed once, and a new launcher intent or recreation discards outstanding result authority.

**Privacy and connections** lists supported destinations without scanning installed apps. **Check on this device** reports the Android version, Dayplan’s microphone permission and AppFunctions availability. It cannot turn on the microphone, grant access or invoke a function. AppFunctions execution remains disabled even if Android reports the service and permission.

### Fit a plan to the time available

With at least two stops, select **Fit to a time limit**, check **Keep** beside any required stops, grant Dayplan one local suggestion and choose a budget. The planner checks every nonempty subset in visit order. It keeps the most stops possible including all required stops, counts the gaps and prefers earlier choices on ties. Keeping a stop allows its time to change. These choices apply to one proposal only.

For Coffee, Study and Walk at 09:00 with 15-minute gaps, a 90-minute budget suggests Coffee and Walk ending at 10:15. **Keep Study** changes that suggestion to Study alone from 09:00 to 10:00. A 30-minute limit cannot fit Study and leaves the original plan intact.

Choose required stops before checking the two grants. Changing a required stop clears both grants. The selected time limit and review heading must agree. Scroll until the whole control is visible before tapping.

Review the new times, required stops and omissions. **Use shorter plan** applies the local change. Stop keeps the original. A clipped or expired review fails closed. After approval Dayplan waits for layout before checking the visible schedule. An unverified update may already have changed the plan. Review it manually before continuing. App handoffs still require fresh consent and approval.

## Build and test offline

Use PowerShell 7 on Windows. Point the variables below to **existing** tool directories. No package manager, Gradle sync, SDK manager, API key, account, device or network connection is required.

| Prerequisite | Tested configuration |
| --- | --- |
| `JAVA_HOME` | JDK 21.0.5, Android Studio's `jbr` directory |
| `KOTLIN_HOME` | Kotlin 1.9.24, Android Studio's `plugins\Kotlin\kotlinc` directory containing `lib\kotlin-compiler.jar` and `lib\kotlin-stdlib.jar` |
| `ANDROID_HOME` for packaging | Android SDK Platform 36 revision 2 and Build Tools 36.0.0 (AAPT2, D8 and zipalign) |

From the project root, run the commands below. The script accepts `-Jdk`, `-Kotlin`, `-Sdk` and `-BuildTools` overrides. Use absolute paths. The defaults are `-CompileSdk 36 -BuildTools 36.0.0`. Missing packages stop the build without a download.

```powershell
.\build.ps1 -TestOnly
.\build.ps1
```

The first command runs [JVM tests](app/src/test/kotlin/dev/local/packlist/) with a fake panel, gateway and clock. The full build repeats them, compiles the Android code, packages `build/packlist-unsigned.apk` and checks DEX identity, alignment, target SDK, launcher, allowed components, package queries and permissions. The [manifest checks](tools/check-manifest.ps1) also verify app identity, label and allowed attributes against deliberately altered copies in memory. No Gradle wrapper or dependency resolution step is involved.

Full builds also run [host tests against Android SDK interfaces](app/src/platformTest/kotlin/dev/local/packlist/). These exercise the Back callback with a fake dispatcher. During a review or run, starting Back cancels work even if the swipe is abandoned. The callback stays registered through release so that a completed press cannot also navigate away. Idle Back follows Android navigation.

**Android 14+ (API 34)** is required for the sensitivity checks. The default build compiles against API 36. The packaged [manifest](app/src/main/AndroidManifest.xml) must match the selected compile SDK, minimum 34 and target 36. The ordinary build outputs are unsigned. Selected workflows ran on offline API 34, 35 and 36 emulators. Physical devices and Play readiness remain unverified.

### Offline emulator checks

After building both variants, `.\tools\sign-emulator.ps1` uses the installed JDK and Build Tools to make and verify disposable test copies in `build/emulator-check/`. The script accepts `-Sdk` and `-Jdk` or reads the same environment variables as the build. It creates a local 30-day test identity, leaves the unsigned originals intact and does not install anything. Both variants share an app ID and test signature, so installing one replaces the other. Never use this key for distribution.

[Emulator checks](tools/emulator-check.py) use Python 3 and existing SDK Platform Tools on Windows. Use only a disposable, account-free emulator with synthetic data, airplane mode on, Wi-Fi off and microphone permission withheld. Install the selected signed test copy separately. The runner checks the console path, emulator property, connectivity settings and package before force-stopping and reopening Dayplan. Set `$serial` to the test emulator serial and `$profile` to its expected absolute data directory.

Run `python tools/test-emulator-check.py` for host-only tests of focus parsing, stale coordinates, tap guards and diagnostics. The emulator runner checks the observed window token before each tap and at each gesture batch. It withholds input on a changed window and uses a separate package check before Back in the destination. The focus check and Android input dispatch are separate operations. A race remains possible, so use only disposable account-free profiles. The `stale-window` emulator suite checks that the planner’s tap is rejected after opening the packing activity, then confirms the current window accepts a manual change.

```powershell
python .\tools\emulator-check.py --serial $serial --profile "$profile" packing
```

Run one suite at a time. The normal fixture is English, API 34, 35 or 36, 1080×2400 portrait at 420 dpi. Require guest mobile data off and no IPv4 route. Use a daytime local clock for the three-stop plan. The `handoff` suite expects Google Calendar and Maps handlers and no Samsung Calendar. It stops at approval. The preview-only `voice` suite needs a fresh Android permission prompt and selects Deny. No script grants a permission or saves a UI tree. See [coverage and remaining checks](docs/progress.md).

For `large-text`, use the same portrait resolution and set system font scale to 1.6 on the disposable emulator before starting. Restore the original scale afterwards. This suite checks guide progress, manual interaction, Stop and grant clearing. The runner does not change the font setting.

The `clipped` regression requires a Google Calendar handler and a short 1080×1300 portrait viewport at 420 dpi. Expect a refusal and a return to the editable plan. Set up this fixture separately.

The `required` suite checks the impossible and feasible Study examples on the standard display. The `clipped-plan` fixture uses 1080×1100 at 420 dpi so the preview fits but the result extends below the viewport. The status must remain unverified, even after scrolling. The `back-gesture` suite requires gesture navigation on the standard display. It checks an idle swipe, reads Dayplan while an edge drag is in progress and reverses it before release.

The `interrupt` suite expects the standard fixture locked to portrait. It rotates the emulator to landscape for one check and restores portrait in a cleanup step. The `timeout` and `review-timeout` suites each wait 62 seconds for an actual approval to expire. The `grant-timeout` suite waits 62 seconds during setup, checks both choices have cleared, then requires new selections to reach review and stops there.

The `sleep` suite puts the emulator to sleep during a run and wakes it. It requires a disposable fixture that returns directly to Dayplan. If Android shows a lock screen, the test stops without attempting to unlock it.

The optional `--account-free outline` test uses the standard API 34 or 36 fixture with only the synthetic packing panel in focus. Android's UI tree supplies the checkbox bounds but omits the painted overlay. The test uses Android shell tools to compare an in-memory strip along the top of each row with its expected color. The image stays inside the guest and is discarded. Only the comparison result is returned. Dayplan has no screenshot code or capture permission.

**Offline handoff tests open the named app.** Use `--account-free maps-return` or `--account-free calendar-return` only on a disposable emulator with no accounts and networking isolated at the host. The flag confirms the operator checked that condition. The script also checks guest settings and the IPv4 routing table. It approves one synthetic Coffee request, checks foreground package ownership, uses Back and reads the status and fresh grants in Dayplan. It never taps Save, signs in or reads the receiving app’s controls. These tests cannot verify search results or saved fields.

The test checks the foreground package in the guest before sending Back. A redirect can prevent the round trip and fails the test. A focus check and a keypress are separate Android operations, so a change between them remains possible. Use a dedicated disposable profile. Independent suites start a fresh Dayplan task root, which does not count as evidence of a successful return.

### Test-only instrumentation

The separate [Android test package](app/src/androidTest/) targets only Dayplan. It requires the installed JDK, Platform 36 and Build Tools 36.0.0. After signing the emulator copies, run `.\tools\build-instrumentation.ps1`. The output is `build/emulator-check/safety-tests.apk`. The script verifies the signature, test-only flag, package identity and instrumentation target. Neither product APK includes this code.

On an authorized disposable offline emulator with one matching signed Dayplan variant installed, install the test APK separately with the test-only flag. Use the same verified emulator serial and profile as above.

```powershell
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
& $adb -s $serial install -t -r --no-streaming .\build\emulator-check\safety-tests.apk
python .\tools\emulator-check.py --serial $serial --profile "$profile" safety
```

Run this suite alone. It starts a fresh owned activity per case, binds only the known synthetic controls, counts checkbox state changes and checks that grants are cleared. The control must change all three items. The expanded suite also changes the target, Stop listener or approval label, hides the row at the moment of approval and marks a different row sensitive during review. Secure windows, sensitive rows, a hidden, transparent, clipped or sensitive Stop button, a transparent parent and simulated obscured touches must produce zero changes. The suite uses real Android window and row flags, with synthetic MotionEvent flags for obscuration. It takes no screenshots, installs no overlays and reads no other app. The six grant cases cover programmatic checks, a transparent control, a modified label, a sensitive grant, programmatic reselection and a removed click handler.

The separate `sleep-review` and `lock` suites require `--account-free`, the disposable offline profile and explicit authorization to interrupt that emulator. The former requires no device credential. The latter requires an already configured disposable credential and an initially unlocked device. Neither suite sets a credential, wakes the device or unlocks it. Run the credential case last, then discard the profile while locked.

The test starts with an enabled Maps approval and intercepts outgoing activities. The host waits for a [live instrumentation status](https://developer.android.com/reference/android/app/Instrumentation#sendStatus(int,android.os.Bundle)), verifies the same offline profile, user and foreground planner window, then sends one sleep key. The test checks the original approval is gone with its handler removed and no dispatch before the ordinary review timeout. For `lock`, [KeyguardManager](https://developer.android.com/reference/android/app/KeyguardManager) must also report a secure device, device lock and keyguard lock while noninteractive. The test uses no screen dump or screenshot.

Run `budget` on the standard display with the same instrumentation APK. The positive control keeps Study within 60 minutes and verifies the edit. Seven refusal cases cover changed requirements after consent, programmatic selection, a changed or hidden option, a sensitive unselected option, an altered time button and an altered review heading. No case may launch an app.

Use `split` with the same test runner to open only the two Dayplan activities in adjacent tasks. Start with a daytime clock. The initial full-screen budget approval must lose its click listener when split starts. A focused packing activity must report multi-window mode, refuse the run and clear its grants without any mutations. A device that ignores [Android’s adjacent launch request](https://developer.android.com/develop/ui/views/layout/support-multi-window-mode) cannot pass this fixture.

For an isolated handoff check, run the same command with `contracts` instead of `safety`. This requires Google Calendar and Maps handlers on the emulator for package resolution. An Android [ActivityMonitor](https://developer.android.com/reference/android/app/Instrumentation.ActivityMonitor) intercepts every outgoing launch during each fixture and returns a synthetic result. Tests compare the outgoing Android object to the displayed receiver and fields, check the status on return and require fresh grants. No event is saved and no Maps lookup runs. Seven fixtures exercise synthetic returns, including a 105-minute Coffee and Study draft with a 15-minute gap. Five refusal fixtures test a one-line draft, clipped payload, altered approval label, sensitive recipient and a window made secure at approval. The refusal fixtures require zero dispatches.

On the preview, `voice-results` intercepts four private activity launches. It supplies synthetic canceled, duplicate, out-of-range and valid stop IDs. The valid case may create an editable suggestion only. No speech service runs. The separate `voice` suite tests the Android permission denial path.

### Isolated cross-app delivery

The [two test-only APKs](app/src/fixture/) exercise a real Android activity launch and cancellation on a disposable, account-free offline emulator. No live Calendar, Maps or account is involved. Build both ordinary APKs and run the disposable signing step first. With the same JDK, Kotlin and SDK variables set, run the following from the project root.

```powershell
.\tools\build-fixtures.ps1
python tools/test-emulator-check.py
```

The build runs isolated sender and receiver tests, signs with the disposable key and checks the compiled manifests. It installs nothing. On an authorized temporary emulator only, install `build/emulator-check/fixture-receiver.apk` first and then `fixture-sender.apk` using the test-only install option `-t`. Never grant additional permissions. The sender and receiver use separate package IDs from Dayplan and from each other. Run the following with the same verified serial and profile as above.

```powershell
python tools/emulator-check.py --serial $serial --profile "$profile" --account-free fixture
```

The runner matches installed APK hashes against the local copies before testing. The receiver accepts only Coffee at 09:00 on 15 January 2035, optionally followed by Study at 09:45 in the emulator’s time zone. It independently checks the delivered fields and displays the two epoch times for comparison with the sender preview. Cancel returns no data. The shared sender labels the save unverified. There is no event storage or Calendar access. See [test boundaries](docs/scope.md#isolated-delivery-test).

Run these targeted suites instead of `fixture` with the same offline arguments and portrait locked at rotation 0. All actions apply only to the disposable pair.

| Suite | Checks |
| --- | --- |
| `fixture-plan` | Start with Coffee, Study and Walk. Stop the first budget review. Keep Study within 120 minutes, approve the edit, verify its schedule, then give separate grants for delivery. Compare the received draft and verify cancellation preserves the local plan. |
| `fixture-interrupt` | Exercise Back, force-stop the test receiver and rotate while it is foregrounded. Check no approval or positive receipt survives. Restore portrait. Recreation can discard the local plan. |
| `fixture-unavailable` | After review temporarily disable only the hash-matched receiver on the disposable owner profile. Attempt approval, restore default state in cleanup and require fresh grants with no automatic retry. |
| `fixture-dialog` | On the exact API 36 portrait fixture, open a visibly labeled dialog from the test receiver. Check that the underlying sender cancels an armed handoff. Compare a tap on Water before, during and after the dialog. The test refuses a different window, size or position. |

The dialog closes by button, Back or a 45-second timeout. No overlay permission is requested. The manifest places a caller restriction on this test activity. The existing Android test shell holds that permission. The receiver itself does not request it. `build-fixtures.ps1 -ReceiverOnly` rebuilds only the receiver. `-VerifyExisting` rechecks the two local signed APKs and 20 negative manifest cases without rewriting or installing them.

## Optional voice preview

The ordinary build excludes the speech activity and requests no permissions. Run `.\build.ps1 -VoicePreview` with the same installed tools to package a separate unsigned `build/voice-preview-unsigned.apk`. This variant adds only `RECORD_AUDIO`, visibility for Android's speech service and a private voice activity. Both builds use the same package ID.

On an empty plan **Suggest stops by voice** opens a consent screen. The preview requires Android microphone permission, two fresh grants, an available on-device service and already-installed US English. Returning from the permission prompt clears both grants and never starts listening. Dayplan accepts a suggestion only within a 12-second window including setup and cleanup. This deadline cannot guarantee a stalled service stops the microphone in time. Say preset names such as “coffee then study then walk”. Only a single exact proposal with distinct names is accepted. It populates the editable itinerary. No phrase can approve or launch an app.

Tap Stop or anywhere else to interrupt. A standalone “stop” or “cancel” anywhere in a partial recognition alternative interrupts the turn. Missing or oversized partial lists also end the turn. Android may omit partial callbacks. Do not rely on voice alone. If speech cleanup throws, Dayplan discards the suggestion and blocks another turn in that preview. Check Android’s microphone indicator and close the preview. Do not speak secrets. The app stores no audio or transcript and never requests a language download. The device's recognition service handles audio. Its behavior needs separate verification before use.

## Original packing exercise

Choose **Open local packing list**. The following rules apply to this panel only.

**Guide me through packing** uses the same two grants and never clicks a checkbox. It outlines the next unchecked item. Check it yourself to advance. The guide compares the whole list after each action and samples for unexpected changes every 300 ms. A mismatched or hidden target, Stop, timeout or touch outside the highlighted item ends guidance. No images or event history are captured.

1. Check **I consent to one run** and **Allow only Dayplan**. Both start unchecked. The only admissible package is `dev.local.packlist`. No other app can be selected in this mode.
2. Select a task. The [session](app/src/main/kotlin/dev/local/packlist/Session.kt) checks the environment before reading any rows. The [Android adapter](app/src/main/kotlin/dev/local/packlist/MainActivity.kt) reads the three known checkbox objects in order. Only item identifiers and checked states reach the planner.
3. The next action appears above the list. Packing proceeds one item every 1.5 seconds. Clearing waits for a distinct **Uncheck** tap naming the item. Approval applies to the displayed action and observed list only. Stop declines the rest.
4. Before each click the session checks the environment and compares the full list to its prior observation. After the click it immediately reads the list again. Only the expected single change counts as success. A failed click, stale state, missing row, exception or uncertain result ends the session without retry. Already completed changes remain.
5. The fixed **Stop** button, a touch outside review, a key press, scrolling, focus loss or pause cancels pending work. The first interrupting tap is consumed to prevent accidental taps on revealed controls. Tap again to edit manually. Runs expire after 60 seconds, including review time. Every subsequent run requires both grants again.

## Safety boundaries

- The adapter rejects a locked or noninteractive device, an unfocused or multi-window activity, a secure window, sensitive or unexpected rows and a missing, inert, relabeled, clipped, transparent or sensitive Stop button. Obscured touch events cancel. Opacity and sensitivity checks include parent views. These are local checks on this activity. They cannot classify arbitrary screens or guarantee detection of every overlay. Packing checks target visibility before each click. Removal review checks all three rows every 300 ms and rechecks the named action and row on approval.
- Manual override works for events delivered to the activity. Stop cancels future work. It cannot undo a synchronous click already in progress. Verification checks local widget state only.
- No text entry, credential handling, screenshot fallback, arbitrary gestures, accessibility service, cross-app overlay, background worker, persistent action history, cloud model call or network permission. There is no general-purpose command parser. The only destructive local example is clearing a checkmark. Sending, purchasing, deleting files and security changes have no execution path.
- JVM tests cover the state machine. Across API 34, 35 and 36, emulator tests exercised widget clicks, Stop, Back, focus loss and expiry. Credential locks, obscured touches and broader OS and layout coverage remain open. See the [manual checks and phased roadmap](docs/scope.md).

Build outputs and local configuration are ignored by Git. Keep signing files, tokens and local paths outside version control.

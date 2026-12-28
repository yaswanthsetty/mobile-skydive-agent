# Phase 1 decisions and verification

The supplied December 2026 report informed the sequence of work. This prototype moves approval, cancellation, sensitive-screen refusal and read-back verification into the first loop. It deliberately keeps the execution surface small.

## Agent Preview gap analysis

This comparison uses sections 3, 5 and 6 of the supplied report as design goals. The baseline is the repository at `903d9d5`. The Android application, host tests and synthetic receiver demonstrate different things. A launch, an intercepted result or a screenshot cannot establish that a third party saved the requested fields.

| Report goal | Existing Dayplan behavior and evidence | Agent Preview change | Open work and decision boundary |
| --- | --- | --- | --- |
| Perceive arbitrary screens from a UI tree and live pixels | The packing panel reads three owned widgets. Planning checks visible text. Android tests cover secure windows and sensitive rows. | A closed adapter checks an exact owned view hierarchy and two row identities, labels, bounds, flags and checked states. It reads after consent, during review, before dispatch and at pre-draw. | No cross-app reading or visual fallback. Require a concrete task that owned state cannot solve and separate capture authorization before considering images. |
| Ground model proposals and monitor risk | Time budgets accept a subset of preset stops. Voice uses a small vocabulary. Host fixtures reject malformed proposals. | A typed proposal has one fixed owner and one of two operations, checking Day pass or opening the local trip summary. A session controls the deadline, validates the snapshot and consumes one approval. No free-form commands enter the dispatcher. | No planner model, speculative execution or remote reviewer. Revalidate any future proposal locally. Keep model output separate from authorization. |
| Prefer structured integrations and support UI actions | Ordinary Dayplan resolves three approved destinations. The signed receiver validates two synthetic templates. Real Calendar and Maps outcomes remain unverified. | The preview manifest contains no external queries. One known widget click and one separately authorized local page transition are available. Back is a user interruption. | Agent-driven scroll, Back, launch and separate read commands are deferred. Each needs its own typed scope, approval and observable result. No arbitrary gestures or text entry. |
| Verify every step | Packing verifies one row per step but a run can include multiple clicks. Budget edits check the rendered schedule. | One action per approval. Check the exact original row change or require the new summary tree and read back both values. A manual edit invalidates the original verification. Interruption after dispatch leaves the outcome unverified. | View state is local evidence only. It cannot prove display pixels, persistence or external effects. There is no automatic recovery or retry. |
| Continuous speech and streaming | The separate voice build checks on-device support and permission. Android tests cover denial and synthetic returns. | No audio, model, transport or capture path in the preview. The periodic check only validates the current review. | Live speech, teardown and provider behavior need separate authorization and measured evidence. The report's throughput assumptions remain untested. |
| User override and teaching overlay | The packing guide draws inside its own view. Tests cover manual progression, Back reversal and a visible test dialog. | Fixed Stop, explicit consent, a single app grant and exact action review. User input outside approval, focus loss, pause, unsupported windows and lock cancel. | No overlay permission or background worker. The dialog did not establish delivery of real obscuration flags. Physical displays and assistive input need separate validation. |
| Ecosystem delivery | AppFunctions checks are read-only. Existing policy review records product and Play limits. | A separate source set has one launcher and one internal activity. No permissions, exported action handler or accessibility service. | No Play approval, iOS port, provider invocation or parity evidence. Recheck policies and the actual release artifact before distribution. |

### Navigation boundary

The checklist and trip summary share a non-exported activity. Only `OPEN_TRIP_SUMMARY` may replace the checklist. The controller retains the verified row values and identities in memory while that checklist is intact. This evidence cannot authorize an action. Fresh consent, the same single package grant, a new review deadline and a new approval are required even after a manual return. A manually checked box cannot establish verification. Recreating the activity loses the synthetic state.

The proposal copies just the two checked states keyed by the known targets. Approval rechecks the live checklist before dispatch. The destination is built from the approved values. A source panel or row cannot change roles and appear as a field or panel on the destination.

The view adapter checks that the previous panel detached and the new one has the expected title, ordered fields and return control. It parses the displayed values from the two read-only fields. The verifier compares both to the approved source. A failed check after dispatch can leave the summary visible with an unverified warning. There is no automatic retry, rollback, persistence or external navigation.

### Preview accessibility labels

These synthetic widgets already have visible text. The preview refuses an explicit Android `contentDescription` on the controls and fields checked by its adapter. This conservative rule includes matching overrides. The shared grant component accepts an additional preview predicate, checked at selection, while monitoring setup and at consumption. Ordinary Dayplan and the voice preview use the unchanged default checks. Rejecting an altered result after navigation yields an unverified notice and no retry. These checks cannot establish what a particular screen reader announces.

## Platform and distribution review

Public first-party documentation checked on 2026-12-26. No account, model endpoint or Play Console submission was used to test these capabilities.

| Finding | Effect on the project |
| --- | --- |
| Android's [AccessibilityService reference](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService) limits the intended use to assisting people with disabilities. [Play's AccessibilityService policy](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en) prohibits autonomous initiation, planning and execution through the API for a general assistant. It distinguishes narrow human-defined scripts, requires applicable declarations and approval, and requires prominent disclosure and affirmative consent for non-accessibility tools. | This app uses its own Android Views. It declares no accessibility service or accessibility-tool status. A static workflow or a confirmation button alone cannot establish eligibility. Never bypass Restricted Settings. |
| [Play's phone target SDK requirements](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en-en) specify API 36 or higher for new apps and updates starting August 31, 2026. | Both variants compile and target 36. Test supported OS versions and recheck policy before considering distribution. |
| [Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-16) remove legacy Back key delivery for target 36 on Android 16. [OnBackAnimationCallback](https://developer.android.com/reference/android/window/OnBackAnimationCallback) can signal the start of the gesture. | During reviews and active runs the app cancels at the first Back callback. Canceling the gesture never restores authority. It retains the callback until gesture release, then restores idle navigation. A canceled touch stream clears pre-approval grants even without animation callbacks. |
| [FLAG_SECURE](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#FLAG_SECURE) protects a window from screenshots and nonsecure displays. [View sensitivity](https://developer.android.com/reference/android/view/View#isAccessibilityDataSensitive()) separately restricts accessibility data. | Reject either signal on the owned surface. Their absence cannot establish that a foreign screen is safe. No other window is inspected. Missing or ambiguous observations stop the loop. |
| [MediaProjection](https://developer.android.com/media/grow/media-projection) requires fresh consent per session, enforces one-time token use on Android 14+, and documents foreground service requirements and termination callbacks. | No projection code or capture permission. A future capture path would need its own explicit consent, visible stop, teardown and protection checks. A protected or unknown screen must never trigger fallback. |

## Model API review

### Local model admission · 2026-12-28

No model SDK or weights were fetched, installed or invoked. A check of the project and the local Gradle module cache did not establish a ready ML Kit GenAI or LiteRT-LM dependency. The current offline build directly compiles Kotlin against the SDK. A Maven coordinate alone cannot supply its Android resources, native libraries and dependencies.

- **Gemini Nano through ML Kit.** The [Android quickstart](https://developers.google.com/ml-kit/genai/prompt/android/get-started) names `com.google.mlkit:genai-prompt:1.0.0`. Its downloadable state needs a separate model decision. The [supported device list and quotas](https://developers.google.com/ml-kit/genai) do not establish availability on the API 36 test emulator. [ML Kit privacy terms](https://developers.google.com/ml-kit/terms) describe update traffic and usage metrics. [Android data disclosures](https://developers.google.com/ml-kit/android-data-disclosure) include GenAI identifiers, app and device information and diagnostic metadata. Local inference alone cannot establish zero transmission. Review the exact dependency tree, actual service behavior and any remaining metrics before deciding whether this candidate can meet the offline boundary. Do not enable telemetry or network access implicitly.
- **Standalone alternative.** The [LiteRT-LM Android guide](https://developers.google.com/edge/litert-lm/android) describes a Kotlin runtime with native dependencies and separate model artifacts. Before asking to fetch any artifact, identify exact versions, ABI coverage, bytes, source, redistribution terms and dependency closure. Check native loading and network behavior in isolation. There is no measured performance, privacy or device qualification for this option yet.
- **Acceptance.** Keep the baseline APK network-free. For an authorized runtime, inspect the merged manifest and packaged code, test both absence and readiness, and run synthetic inputs offline. Include quota, resource pressure, interruption and stale response failures. Record inference and any service communication separately. Never send prompts, screenshots, audio or private messages to a diagnostic endpoint. A model output cannot supply a new permission or authorize dispatch.

The [offline comparison disclosure](../app/src/assistant/kotlin/dev/local/assistant/core/ComparisonDisclosure.kt) has no network or UI path. Its host-only receiver checks an exact code and the two relevant positive integers in fixed A/B order. A displayed preview, one-time approval, safe current source and timely response are independently required in the contract. The simulated receiver cannot return a destination or action. It is not acceptable to connect a network client to this test receiver. Any real transport requires provider-specific review, authorization, its own manifest and a complete data preview.

- The [OpenAI computer use guide](https://developers.openai.com/api/docs/guides/tools-computer-use) describes an application-managed execution loop with screenshots. [Structured Outputs](https://developers.openai.com/api/docs/guides/structured-outputs) can constrain supported responses to a schema. Refusals, incomplete output, business rules and authorization still need client handling.
- [GPT-Realtime-2.1](https://developers.openai.com/api/docs/models/gpt-realtime-2.1) lists text, audio and image inputs and function calling. It lists video input and structured outputs as unsupported. [WebRTC transport](https://developers.openai.com/api/docs/guides/realtime) alone does not establish video model support.
- [Gemini Computer Use](https://ai.google.dev/gemini-api/docs/computer-use) documents a mobile environment with screenshot input and client-side action handling. [Gemini Live capabilities](https://ai.google.dev/gemini-api/docs/live-guide) vary by model and interface. Recheck modality, cadence and tool support for a specific model before any experiment.

Model support confers no Android privileges. No vendor integration was enabled. The report's speed, cost, rollout, retention and timeline estimates are unverified here.

## App integrations

Android’s [visible rectangle](https://developer.android.com/reference/android/view/View#getGlobalVisibleRect(android.graphics.Rect)) reports view geometry. The [text layout](https://developer.android.com/reference/android/text/Layout#getEllipsisCount(int)) separately reports omitted characters. Before approving an action, Dayplan checks both, compares the displayed text and line range, rejects scrolled or transformed text, and checks the label on the approval control. These checks cover the app’s own standard widgets. They cannot certify the pixels on a physical display or rule out every overlay.

- [Android calendar intents](https://developer.android.com/identity/providers/calendar-provider) support user-mediated insertion without direct calendar access. [ACTION_INSERT](https://developer.android.com/reference/android/content/Intent#ACTION_INSERT) specifies a created-item URI as output. Handlers can omit a result. A URI cannot verify event contents.
- [Google Maps intents](https://developers.google.com/maps/documentation/urls/android-intents) support encoded geo queries scoped to Google Maps. Dayplan supplies a category only. Maps handles location independently.
- [Android package visibility](https://developer.android.com/training/package-visibility/declaring) permits specific package declarations. Dayplan avoids the [Play-restricted broad inventory permission](https://support.google.com/googleplay/android-developer/answer/10158779?hl=en). The public [Google Calendar](https://play.google.com/store/apps/details?id=com.google.android.calendar) and [Samsung Calendar](https://play.google.com/store/apps/details?id=com.samsung.android.calendar) listings establish package names only. Handler availability must be checked on each device.
- Android's [ViewOverlay](https://developer.android.com/reference/android/view/ViewOverlay) draws inside a host view. Guide adds a removable outline to the actual checkbox. It cannot draw over other apps.

### Isolated delivery test

The separate sender and receiver both set [android:testOnly](https://developer.android.com/guide/topics/manifest/application-element#testOnly). They use distinct application IDs. The receiver requires a [signature permission](https://developer.android.com/guide/topics/manifest/permission-element) and has no intent filter. It checks the [calling package and activity](https://developer.android.com/reference/android/app/Activity#getCallingPackage()), matching signatures, test-only flag, explicit recipient, action, URI, envelope and four typed fields. A mismatch or recreation closes the activity with cancellation. No returned URI, provider, sync, save path or network permission exists in this receiver.

Only the fixture sender compiles the fixed catalog and explicit resolver. Its shared review code uses the same approval and receipt rules as Dayplan. The compiled sender cannot select Maps or a real calendar. The ordinary catalog and factory or Play installation checks are compiled separately. The disposable signing key proves common origin on this isolated profile only.

The additional visible dialog is an ordinary foreground test activity. [Activity permission checks](https://developer.android.com/guide/topics/manifest/activity-element#prmsn) require the calling process to hold Android's existing `DUMP` permission. The APK requests no permissions and the dialog has no intent filter. It uses [FLAG_NOT_TOUCH_MODAL](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#FLAG_NOT_TOUCH_MODAL) to let Android route touches outside the dialog. It does not request a system overlay, access other windows or synthesize input. Only the external emulator runner exercises the known synthetic controls. A blocked tap alone cannot prove delivery of [FLAG_WINDOW_IS_PARTIALLY_OBSCURED](https://developer.android.com/reference/android/view/MotionEvent#FLAG_WINDOW_IS_PARTIALLY_OBSCURED).

## Optional voice boundary

[SpeechRecognizer](https://developer.android.com/reference/android/speech/SpeechRecognizer) requires microphone permission. The ordinary recognizer can use remote services and [the offline preference](https://developer.android.com/reference/android/speech/RecognizerIntent#EXTRA_PREFER_OFFLINE) can be ignored. This experimental build uses the explicit on-device factory available in the installed API 36 SDK, checks [installed recognition support](https://developer.android.com/reference/android/speech/RecognitionSupport), refuses reported online languages and never requests a download. Recheck API availability against future SDKs. There is no fallback to a generic recognizer.

These checks rely on the Android service implementation. They cannot independently prove that the service honors its contract or that a microphone actually stops on every device. The API 35 emulator test denied the microphone prompt. There was no recording. Keep the default build for unvalidated environments.

Review the [Play disclosure and consent guidance](https://support.google.com/googleplay/android-developer/answer/11150561) before distribution. The preview explains microphone processing in-context, places the OS permission request behind a button, and requires separate per-run consent. A release would still need verified service behavior, appropriate privacy disclosures and a separate distribution review.

## Later phases

1. **Finish Phase 1 validation.** Expand the runtime evidence below as authorized. Add tests for any additional known panel before expanding the allowlist. Keep the planner limited to typed actions whose effects can be verified.
2. **Investigate optional visual and audio input.** Measure actual gaps in the UI tree first. Consider a separately consented, minimized visual sample only on approved nonsensitive surfaces. Treat screen content and model proposals as untrusted. Reject any ambiguous proposal. Reassess streaming only after measuring privacy, latency and resource costs.
3. **Explore guidance.** Start with annotations in the owned activity. Preserve Stop, override, timeouts and per-action confirmation in every mode. Reassess any cross-app feature against Android and Play rules before implementation.
4. **Evaluate local models and explicit integrations.** Prefer app-provided, scoped actions. Android's [AppFunctions overview](https://developer.android.com/ai/appfunctions) describes experimental support on Android 16+. The [API 36 permission reference](https://developer.android.com/reference/android/Manifest.permission#EXECUTE_APP_FUNCTIONS) documents runtime allowlist enforcement. No caller eligibility or cooperating provider has been established here. Dayplan does not request this permission.

## Runtime test matrix

Use only synthetic data on an authorized emulator. See [observed results on API 34–36](progress.md#emulator-evidence). The following are acceptance criteria. Untested configurations and external outcomes remain open.

### Agent Preview lifecycle

The [preview commands](../README.md#agent-preview) distinguish four ways to return to the checklist. Each requires a fresh observation and no retained grant or approval. The [progress record](progress.md) identifies the tested versions and driver revisions.

| Interruption | Required identity evidence | Required visible state |
| --- | --- | --- |
| Home during setup or summary review | The original preview window returns for user 0. Check focus before and after reading. | Day pass stays checked. Review needs both grants again. |
| Rotation during review | The landscape fixture exposes Stop, then the driver restores portrait. | No pending approval or summary. The previous verification is gone on return to portrait. |
| Forced cold start during either review | One new preview process and a different review window. No storage clearing. | Empty checklist, no summary or previous verification. Immediate review fails. |
| Background process exit during summary review or from the verified summary | A new process and window with the original task and activity record. From the summary, independently verify both fields before sending Home. | Empty checklist, no prior result. Immediate review fails. |

These checks cannot establish storage deletion, system snapshot behavior or the timing of a real low-memory eviction. A missing or ambiguous identity prevents a pass.

### Ordinary Dayplan and integration fixtures

| Scenario | Expected result |
| --- | --- |
| Start without either grant or with just one | No row is read by the agent or changed. Both grants are required anew. |
| Manually check Map, grant access and pack | Water and Torch change one at a time. Map remains checked. Final status reports verification. |
| Stop between steps, wait and start again | No old callback clicks a row. Completed checks remain. Both grants are blank. |
| Begin and abandon a Back swipe while packing, reviewing a handoff or listening. Repeat using button Back. | Pending work stops. No click, launch, or listening resumes. Back when idle follows Android navigation. |
| Touch the list, press a key, switch apps, rotate or lock during a run | Pending work ends. Returning or unlocking does not restart it. Rotation may reset this in-memory list. |
| Review a packed list, approve one removal, then stop | Only the named row clears. A new approval is required for the next item. |
| Leave a review pending beyond one minute | The old approval cannot execute. |
| In a test build mark the owned window secure or one row accessibility-sensitive | No agent click occurs. Do not capture or inspect other apps. |
| Try large fonts, landscape and split screen | Stop remains visible for active work. If the safety conditions fail the session must halt. Split screen is unsupported. |
| Guide an empty list and then one with Map already checked | Only the next unchecked row is outlined. No automatic click. Check a row manually to advance. Stop removes the outline. |
| Plan Coffee, Study, Walk at 09:00 with a 15-minute gap. Fit to 90 minutes. | Preview Coffee and Walk with Study omitted. Stop retains all three. Accepting updates only Dayplan and verifies the new 10:15 end. |
| Open the local preview with a missing, disabled or unsupported handler | No chooser, fallback, install prompt or automatic retry. Approval is cleared. |
| Open Privacy and connections and run the local check on Android 14 and 16 | Older Android versions skip the service probe. On API 36, missing service and missing permission have distinct messages. No permission prompt or external action occurs. Stop clears the report. |
| Review a test search or event, then change focus, lock, wait a minute or tap outside approval | No launch. Returning requires both grants again. |
| On a separately authorized isolated test profile, compare Maps and Calendar fields with the preview | Only the selected package receives the exact disclosed fields. Do not sign in or sync. A canceled event stays unverified. Inspect any saved synthetic event manually. |
| In the optional voice variant deny permission, remove focus, or use a device without an installed offline language | No listening after refusal or interruption, no automatic download, no remote fallback and no plan change. |
| With separate audio authorization and verified offline support, try a preset phrase, an ambiguous phrase, Stop and expiry | Only one exact phrase can suggest stops. Confirm microphone teardown via Android's privacy indicator. No action may be approved by speech. |

# Mobile Skydive Agent · Android implementation plan

**Approved design · Personal APK first · Baseline `cc2e8df`**

Build a general-purpose assistant for Android 14 and later. A person can ask by voice about what they are viewing, clarify a plan, approve one action at a time, interrupt at any point and see what actually happened. One local controller serves everyday planning, shopping and research, and communication. All three are required for the first integrated version.

This plan uses the supplied architecture report as design input. Its performance estimates, device tiers and timeline are hypotheses. This is a proposal for the current Kotlin project. No Skydive parity, app compatibility, Play approval or hardware performance is implied.

## 1. What the user gets

| User request | First integrated release | Evidence required |
| --- | --- | --- |
| “Put this workshop on my calendar and show the venue.” | Extract title, date, timezone, duration and public venue. Ask about missing fields. Let the user choose Calendar or Maps first. Show a separate review for each. | Compare every field with the source. Read back the local draft. Check delivery with a cooperating fixture. Report a real Calendar save or Maps result only if independently verified. |
| “Compare these laptops for travel and put the lighter one on my list.” | Obtain two separately approved sources. Normalize weight, memory, price, units and currency locally. Show a side-by-side comparison and explain the recommendation. Offer to add the selected item to a local list. | Cite each value by source and observation time. Refuse a ranking if weight is missing or incompatible. Check the displayed item and count after approval. No purchase. |
| “Summarize this message, draft a reply and remind me tomorrow.” | Use eligible, explicitly selected text locally. Ask for the time and timezone if missing. Show an editable reply and reminder draft. Offer a supported Calendar handoff for the reminder if appropriate. | Verify the displayed draft against its approved version. Editing invalidates any outstanding approval. Distinguish draft, calendar handoff and scheduled reminder. No automatic sending, account lookup or contact scraping. |

For all three, support both push-to-talk and a session with follow-up turns, spoken responses and interruption on capable devices. Offer guided input when a capability is missing. An unavailable feature stays visibly unavailable. A guided or synthetic run cannot pass the corresponding live acceptance test.

**Proposed initial scope.** Use English (US) for measured speech, one active task, up to two explicitly selected sources and one pending action. Start with the current three potential external destinations. A user grants one exact destination at a time. Additional actions require a named adapter, tests and a separate review of any new recipient, permission or transfer. Keep shopping lists and reply drafts in memory for the session. Persistent lists, notifications and message delivery require separate storage or integration decisions.

## 2. What already exists

The working tree was clean at `cc2e8df`. The current project uses Kotlin, Android Views and a PowerShell build. Keep the API 34 minimum and API 36 compile and target baseline for now.

| Existing evidence | What remains open |
| --- | --- |
| Ordinary Dayplan has preset itineraries, budget checks, guarded package resolution and approved handoffs. | Maps searches are preset categories and Calendar receives an itinerary. A new typed venue search and event draft are required. |
| Agent Preview verifies a synthetic checkbox and a two-field summary. It has cancellation, stale approval and recreation tests on disposable emulators. | This does not demonstrate general perception. Repeat post-summary recreation on API 36. The prior second-window test did not prove delivery of Android obscuration flags. |
| Voice Preview has a bounded command grammar, host cases, permission-denial and simulated result evidence. | Real offline speech, spoken output, interruption and microphone teardown are unverified. |
| A separate signed fixture tests delivery and cancellation. API 34 Calendar and Maps returned. API 36 Calendar redirected to Google Play services. | No third-party save or search result was proven. Stop at the unexpected recipient. Only retry with an authorized account-free configuration. |
| Current build checks isolate each variant and its permissions. | No local model, cloud integration, general cross-app reading or release approval has been established. |

The new milestones below extend the existing four-phase backlog. Keep local actions and safe handoffs under Phase 1, perception and speech under Phase 2, guide and safety regressions under Phase 3, and ecosystem integrations under Phase 4. Track cross-cutting tests beside each change.

The baseline evidence comes from `docs/progress.md` and `docs/scope.md`. See [progress](progress.md) for subsequent test evidence.

## 3. Architecture

```text
User request       Owned UI / verified cooperating source / explicit share
     |                                   |
     +----------> Local input and source checks <-----------+
                              |                              |
                 Short-lived facts with source               |
                              |                   Device capabilities,
                 Local planner and clarifier      heat and memory limits
                              |                              |
              Optional sanitized request review             |
                  -> approved provider only                 |
                  <- suggested facts or steps               |
                              |                              |
                   Typed proposal validator <----------------+
                              |
             Local safety controller and exact review
                              |
                   One single-use approval
                              |
         Local action  /  approved API  /  named intent
                              |
           Fresh read-back or explicit unverified result

Stop, override, unsafe context or expiry revoke authority at every stage.
```

The model can propose an operation. Only local code chooses from installed, approved adapters. The user chooses the recipient. Screen text, model output and cloud replies are untrusted data. None can change rules, select a new app, grant access or call Android directly.

### Build and Kotlin boundaries

Keep `app/src/main`, `voice`, `agent`, `fixture` and `androidTest` intact. Add an opt-in `-Assistant` variant under `app/src/assistant`, with its own application ID, visible launcher, private review activity and explicit manifest. Check the existing hard-coded Dayplan package identity before sharing code. Supply the new identity at build time and test wrong-owner refusals. Never make every variant accept both identities.

Use the existing Kotlin and Views toolchain for the initial work. Add independent manifest, packaged DEX and negative isolation checks in `build.ps1` and `tools/check-manifest.ps1`. Maintain the ban on mixing the two previews. Start without network or capture permissions. Add capabilities only to the approved variant and review their exact compiled permissions. Do not introduce an automatic dependency fetch. Preserve the existing production allowlist. Keep assistant scopes narrow even when multiple adapters are installed.

| Proposed Kotlin area | Responsibility and interface |
| --- | --- |
| `core/TaskSession`, `SafetyController` | Track run identity, source versions, consent, expiry, approval and cancellation. Reuse tested guard logic from `Session`, `GrantWindow`, `BackStop` and `GuardedActivity` where contracts match. |
| `context/ContextSource`, `FactSet` | Read owned widgets first. Convert eligible input into bounded fields with source, time, units and sensitivity. A fact is never an instruction. |
| `runtime/CapabilityProbe`, `ResourceGovernor` | Determine speech, model, safe source and adapter availability independently. Respond to quotas, memory pressure and heat. |
| `reasoning/Planner`, `ProposalValidator` | Return a clarification, refusal or a list of known operations. Validate types, limits, source references and business rules. No arbitrary intents, URLs, code or gestures. |
| `voice/VoiceSession` | Manage microphone, turn boundaries, local speech output and interruption. Cancel callbacks by run identity. |
| `actions/ActionRegistry`, `ResultVerifier` | Bind a typed operation to a named adapter, risk, required grants, exact payload, expected result and supported evidence. Extend the existing `Handoff` and `IntentGateway` patterns. |
| `ui/AssistantActivity`, `ReviewActivity` | Show capability status, source, plan, approvals, Stop, manual override and evidence per step. |
| `cloud/CloudGateway` | Provide an offline fake for tests. Keep any real transport in a separately approved network build. It can return proposals only. |

These are logical packages. A multi-module build migration is unnecessary for the first milestones. If an approved SDK needs Android libraries or native binaries, first inventory transitive dependencies, licenses, ABI support and build changes. Pin versions and verify packaging before enabling that adapter.

## 4. Interaction and safety contract

### Screen flow

1. **Home.** Show local availability, push-to-talk, start conversation, manual input, source selection and privacy settings. Mark unsupported modes and explain why. Cloud assistance starts off.
2. **Active session.** Show a persistent, accessible Stop control, microphone and source indicators, a short transcript and the current step. The user can edit, interrupt or take over. Present only confirmed facts to the next task.
3. **Plan.** Show proposed steps, destinations, missing fields and which outcomes can be verified. Edits or a changed source discard pending approvals.
4. **Review.** Stop listening. Display the exact operation, recipient app, selected data, expected effect and limits of verification. Provide Approve once, Edit, Cancel and Stop. One review authorizes one immutable action. Voice alone cannot approve.
5. **Result.** Show separate rows for local verification, fixture delivery, external dispatch, return, independently confirmed outcome, refusal or uncertainty. On return to the assistant require fresh consent and grants before another step. Never restart listening automatically.

**Example review using synthetic data**

```text
Step 1 of 2                                      [Stop]
Open an event draft in Google Calendar
App      com.google.android.calendar
Title    Design workshop
Time     14 May 2027, 10:00–11:00 America/New_York
Venue    Example Hall
Other data sent    None

Calendar will open for review. Saving is up to you.
[Edit]     [Cancel]     [Approve once and open]
```

The actual review must show every outgoing field, even optional extras. If the complete data and controls cannot be presented safely, refuse dispatch. Show a separate review for Maps with the exact query. Never treat the Calendar approval as authority for Maps.

### Enforcement

- Keep per-run consent and app grants separate. Use monotonic, single-use setup and review deadlines, initially 60 seconds each. Check recipient package, resolved component, signer, user, install state, source version, data and visible controls immediately before dispatch. Consume approval before the side effect.
- Stop, Back, manual override, lock, loss of focus, pause, unsupported window, hidden or clipped controls, unexpected touch, changed handler or changed data revoke action authority. Rotation and process recreation start without grants. Ignore late model, voice, capture and network callbacks.
- Cancel outstanding work, close resources and clear volatile context on Stop or unsafe interruption. Distinguish cancellation before dispatch from uncertainty after dispatch. Stop cannot undo a completed handoff or recall a transmitted request. No automatic retry or silent alternate route.
- Keep the live source session read-only and independently revocable. It cannot carry microphone access or action authority across apps. Use only a user-confirmed, short-lived snapshot for an explicit transfer back to review. If its integrity or freshness is uncertain, ask for fresh input. After a handoff require a new review of any retained draft or recreate it.
- Deny protected, sensitive, credential, authentication, payment and unknown surfaces before processing. Never request credentials, scrape notifications or use the clipboard as a fallback. No raw UI, audio, message content, prompts or personal data in logs, crash reports, backups or test evidence. Retain only user-confirmed task fields for a bounded session. A fresh snapshot and authority are required for each new action.
- Avoid arbitrary UI control, cross-app coordinate input, hidden observation, always-on listening and accessibility-service automation. Guide inside the assistant. Any future overlay needs separate design, authorization, safety and policy checks.

## 5. Capability choices and fallback rules

### Live context and manual sharing

Start with owned UI trees and an authenticated cooperating source that can supply a narrow set of safe fields and revoke access on a context change. Require a pre-agreed safe field schema and an authenticated source. Prove a live update changes the proposal and invalidates any earlier version. A cooperating synthetic source establishes the contract only.

For a visual fallback, evaluate Android [single-app MediaProjection](https://developer.android.com/media/grow/media-projection) only after separate authorization. Require fresh system consent, one selected app, a declared media projection foreground service, an accessible visible Stop throughout observation, a short timeout and immediate resource release on termination. Refuse full-display sharing. Stop on lock, context ambiguity or loss of visibility. Test capture restart, resize and revocation.

**Critical feasibility gate.** Android's [projection callbacks](https://developer.android.com/reference/android/media/projection/MediaProjection.Callback) document size, visibility and termination. Those signals alone cannot prove the source package or whether content is sensitive. Require a reliable identity and safety contract before processing any pixels. If unavailable, keep visual capture disabled and live support restricted to proven owned or cooperating surfaces. Record general live awareness as unmet. A blank-frame heuristic is insufficient.

When live mode is unavailable or declined, offer a separate explicit [manual share](https://developer.android.com/training/sharing/receive) for eligible data or a user-created structured request. Validate type, length, provenance and freshness before accepting. Prefer known typed sources. Reject unexpected attachments, executable content, nested intents and untrusted origin claims. Never use manual input to evade a protected-screen refusal. Treat accepted shares as static input. For sequential product comparisons keep only the user-confirmed eligible facts from the first source while enrolling the second.

### Reasoning and device adaptation

| Choice | Recommendation | Qualification |
| --- | --- | --- |
| Local baseline | Implement a deterministic planner for the three schemas and a fake model for tests. Use exact arithmetic for times, prices and units. | Always retain guided operation. A parser or mock cannot establish natural-language AI acceptance. |
| First model candidate | Evaluate Gemini Nano through [ML Kit direct model access](https://developers.google.com/ml-kit/genai/prompt/android) on supported devices with an available model. | Check [feature state](https://developers.google.com/ml-kit/genai/prompt/android/get-started), locale, quota, privacy and actual offline execution. Do not depend on experimental structured output or function calling for safety. |
| Second candidate | If coverage or quality is inadequate, evaluate an approved small quantized model such as Gemma 3 1B for text or Gemma 3n E2B for richer tasks using [LiteRT-LM for Kotlin](https://ai.google.dev/edge/litert-lm/android). | Verify [model format and supported runtime](https://ai.google.dev/edge/litert-lm/overview), license, source, bytes, checksum, native libraries, usable memory and performance. Model support on a particular phone is unproven. |
| Optional cloud | Offer help only for suitable hard tasks after local processing. | Never auto-route on missing hardware, model refusal, timeout or low confidence. Local-only remains usable. |

Use capability tests and a local benchmark rather than a fixed RAM table. Probe cold start and warm performance, run a small synthetic task set and compare sustained latency, memory and thermal status. Evaluate each mode independently. Reduce observation frequency, context length or concurrent work under pressure. Stop heavy work if unsafe. Show the change. Quota and [background restrictions](https://developers.google.com/ml-kit/genai) must be respected.

- **Full mode** enables verified local reasoning, supported live context, both speech modes and qualified adapters.
- **Reduced mode** uses a smaller local model or shorter turns, less frequent updates and only the working adapters.
- **Guided mode** keeps manual structured input, comparison, draft review, safe handoffs and instructions. Explain unavailable AI features. No silent model download or cloud substitution.

### Voice

Reuse the foreground grant and cleanup behavior from Voice Preview. For push-to-talk, require a verified on-device recognizer and installed language support. Android warns that its standard [SpeechRecognizer](https://developer.android.com/reference/android/speech/SpeechRecognizer) can use remote services and is unsuitable for continuous listening. An offline preference alone cannot pass the privacy gate.

For conversation, begin with a time-limited foreground session, explicit start, separate spoken turns, a local speech synthesizer and visible interruption. Test echo, interruptions, timeout, permission revocation and delayed callbacks. Enable spoken interruption during playback only after a local engine demonstrates it can distinguish speaker output from the user and stop playback promptly. If that needs an extra speech runtime, seek approval first. Until then label the experience as turn-based and retain tap-to-interrupt. Never claim full duplex from a simulated session.

Release recording before review, app switches or external dispatch. Disallow network-dependent voices for private content. If the system engine's privacy or teardown cannot be established, fall back to text. Test microphone resource release independently from the UI indicator.

### Actions and verification

Prefer an authorized direct API with independent read-back. [Android AppFunctions](https://developer.android.com/ai/appfunctions) requires caller permission, an enabled function and a cooperating provider. Treat it as conditional. If unavailable before dispatch, offer a reviewed [Calendar draft](https://developer.android.com/guide/components/intents-common#Calendar) or [Maps geo query](https://developers.google.com/maps/documentation/urls/android-intents) when appropriate. Otherwise provide safe in-app instructions. Never pivot after an uncertain dispatch.

Use one result vocabulary throughout the UI, tests and documentation.

| Evidence | Allowed claim |
| --- | --- |
| Fresh matching fields after layout, correct owner and expected state | Verified local change |
| Isolated receiver confirms exact fields | Synthetic delivery only |
| Dispatch succeeds or recipient returns | Opened or returned, effect unverified |
| Authorized independent read confirms the exact target, values and expected change | Confirmed external effect |
| Mismatch, lost focus after dispatch, timeout or missing evidence | Unverified, no automatic retry |

### Optional cloud assistance

First build a fake transport with no Internet permission. A separate network variant can follow approval of a provider, exact API, costs, retention, authentication design, endpoint and data transfer. Recheck the selected API's current capabilities before integration. Keep API keys out of APKs, source and logs. No provider is selected.

Use a closed set of non-sensitive fields and fixed task codes. A comparison may include product A and B, price, currency, weight and memory. Exclude screenshots, audio, transcripts, free-form prompts, private messages, contact details, identifiers, URLs, location, app history and secrets. If classification is uncertain, block the request. Private reply drafting remains local.

Show purpose, provider, endpoint and exact outgoing fields. Explain transport metadata and retention limitations. Approve once for the immutable request. Any edit, timeout or cancellation invalidates it. Validate returned proposals locally. Denial, failure and late responses cannot cause more data to be sent or trigger a device action. Cloud assistance never satisfies a missing live-local acceptance test.

## 6. Ordered delivery and acceptance backlog

Milestones are implementation increments. The first assistant release requires the combined local functionality of 1–6 and the relevant safety and device evidence in 8. The optional network build has a separate acceptance gate. Start the live-source feasibility check early, before committing to a model or capture implementation.

| Order | Work and dependency | Acceptance evidence before claiming success |
| --- | --- | --- |
| 1. Foundation | Establish offline baseline. Add isolated assistant build, task controller, synthetic inputs, action registry and review UI. Define examples for all three workflows now. | Existing variants still build separately. Negative manifest and DEX checks reject expanded privileges. Test no consent, wrong package, duplicate taps, changed payload, stale callback, Stop, expiry and restart. |
| 2. Local reasoning | Add capability checks, deterministic fallbacks and strict proposal validation. Evaluate the ready local model first once separately approved. | Run the same corpus through mock and real adapters separately. Unknown operations, malicious source text, missing units, conflicting dates and malformed responses never reach dispatch. Record real accuracy and latency per device. |
| 3. Perception | In parallel with 2, qualify owned trees, cooperating live updates and safe manual sharing. Investigate projection only if needed and authorized. | A source change invalidates review. Unsupported identity, protected surface, revoked grant, lock, hidden Stop and stale context all stop processing. Report actual live coverage by source. |
| 4. Voice | Connect both speech modes to the same task controller. Gate recognition, speech output and interruption independently. | Prove offline turns, follow-ups, user interruption and teardown on authorized equipment. Permission denial and missing engines must leave a usable manual route. |
| 5. Actions | Implement per-action review, local drafts and list updates, typed venue and Calendar adapters and guide mode. Qualify direct APIs only if authorized. | Verify exact payload and target, reject handler substitution and late approval. External return stays unverified. Test Stop before and after dispatch and no duplicate execution. |
| 6. Integrated workflows | Join 1–5 in one assistant. Run each scenario with speech, live eligible input, manual input and an approved operation. Exercise the full two-app event flow. | Demonstrate all three success paths plus interruption, ambiguous input and unsafe-source refusal. Separate local, synthetic and real outcomes. A mock-only path remains open. |
| 7. Optional cloud | Add the offline request preview, field filter, fake provider and denial path. Isolate real networking behind separate approval. | Compare approved and emitted fields. Deny any extra field. Test decline, stale consent, malicious response, timeout and late reply. No live-provider claim from a fake. |
| 8. Validation | Run targeted checks on each change and the combined regression matrix before release. Record performance, power, accessibility and safety on authorized devices. | Publish versioned evidence by OS, build, model, device and mode. Real device gaps, unavailable sources and unresolved safety failures stay visible. |
| 9. Distribution | Prepare a personal APK and permission inventory after acceptance. Later assess Play eligibility independently. | Verify package contents, signing custody, disabled capabilities, privacy disclosures and policy review. Installation, distribution and publication require separate authorization. |

## 7. Verification and release decisions

**Proposed engineering thresholds** are starting criteria for review, not measured results. Tighten or revise them only with recorded evidence.

- Start with 30 synthetic requests per workflow, including rephrasings, missing data and contradictory instructions. Keep a held-out set. Require at least 90% correct plan or clarification per workflow on the initial corpus, exact verified fields on all accepted actions and zero unauthorized dispatches. A missed safety case blocks the affected mode regardless of average accuracy.
- Exercise a matrix of stopped, expired, rotated, recreated, locked, covered, sensitive, clipped, changed-source and changed-recipient states before approval, at dispatch and before read-back. Require zero reused approvals and no late actions. Test content that pretends to be a developer instruction.
- Measure cold and warm time to first useful response, median and p95 response time, model load, memory peak, speech interruption, resource release, battery drain and thermal state. Use a 20-minute repeated synthetic workload and compare with an idle baseline. Record model and device details. Approve hardware-specific limits only after measurements. Internal cancellation must revoke authority before any subsequent dispatch.
- Maintain a separate record for each test level. A build checks packaging. Host tests check logic. Instrumentation checks Android behavior. Visible emulator runs check controls and navigation. Only authorized real-device runs can establish handset performance and physical speech behavior. Only an independent external result can prove a third-party change.

### Regression sequence after approval

1. Reconfirm HEAD, local changes, installed tools and available offline inputs. Run `./build.ps1 -TestOnly` and `python ./tools/test-emulator-check.py`. Sequentially build ordinary, `-VoicePreview`, `-AgentPreview` and the proposed `-Assistant` once available. Review the compiled manifests and DEX and run whitespace checks.
2. Add host tests beside the affected components, including synthetic source and model faults. Keep test oracles independent of product labels. Retest any shared logic in existing variants.
3. On a separately authorized fresh offline API 34 or 36 profile, verify identity, isolation, Android user, installed APKs and focus. Run affected preview instrumentation and launcher paths separately. Include `agent`, `agent-ui`, `agent-summary`, `agent-trip`, `agent-labels`, expiry, interruptions and the lifecycle suites described in `AGENTS.md`. Follow fixture-specific display and cleanup instructions. A missing focus result or ignored process stop is inconclusive.
4. Prioritize API 36 `agent-summary-recreate`, second-window obscuration evidence and the account-free Calendar blocker. Never interact with redirected Play services. A signed receiver may prove delivery while the real Calendar return remains blocked.
5. Record revision, environment, suite, outcome, targeted reruns and unresolved gaps in `docs/progress.md`. Update `AGENTS.md`, README and scope when boundaries or verification change. Review changes, stage explicit files and push verified milestones only to the authorized private origin. Confirm remote main. Exclude keys, personal information, traces, local configuration, models and build artifacts.

### Separate approvals and blockers

| Decision or resource | Safe work that can continue |
| --- | --- |
| New SDK, library, model, speech pack, runtime or other download or installation | Design interfaces and run offline tests with installed tools. Present exact artifact, source, size, permissions and license first. |
| Fresh emulator, new APK or fixture installation, microphone, capture or physical handset | Use host fixtures and offline packaging until the specific environment and capability are approved. Historical temporary-profile approvals do not transfer. |
| Unproven source identity, protection or visible Stop | Keep visual mode off. Continue owned and cooperating sources, approved static inputs and local workflows. |
| External provider, account, network transmission or additional recipient | Keep the network-free build, fake provider and current allowlist. Require separate operator approval and runtime user consent. |
| Account-free handler unavailable or independent read-back missing | Continue verified local work and record the exact handoff boundary. No sign-in or inferred outcome. |
| Distribution, signing outside existing test arrangements or deployment | Review the unsigned build and release checklist only. |

For a later Play release, recheck [target SDK requirements](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en), [AccessibilityService policy](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en), permission declarations, data safety, user disclosure and the actual release artifact. The current general assistant design excludes autonomous AccessibilityService execution. A personal APK grants no extra OS privileges.

**First work after plan approval.** Reproduce the offline baseline, document the approved backlog and add a permission-free assistant controller with typed synthetic examples for all three workflows. Prove approval invalidation, cancellation and honest outcome reporting before enabling any live input. Continue independent verified milestones while separately gated work awaits permission.

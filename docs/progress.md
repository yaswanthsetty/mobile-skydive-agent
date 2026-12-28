# Mobile Agent progress

## Current goal

> Build a permission-safe Android mobile agent that completes one useful task on the device: create and verify a local time-block draft. Preserve the existing typed controller, source revision checks, consent, exact app grant, separate deadlines, Stop and fresh post-layout verification. Observe an approved source, generate a typed proposal, show the exact fields, require separate approval, execute one local action, read the result again and report VERIFIED_LOCAL, STOPPED or UNVERIFIED without retrying. Use replaceable model, voice, perception and runtime adapters, but keep validation, destinations, permissions and execution under local control. Iterate through focused host, SDK, instrumentation and emulator tests, then run the full offline build and manifest/DEX isolation checks. Do not add network access, capture, AccessibilityService, MediaProjection, overlays, arbitrary gestures or text entry unless separately authorized.

## Resume here · 2026-12-28

**Host-tested.** From `3139f47`, the time-block change passed 41 new draft cases and 123 existing controller cases, runtime and synthetic voice checks, SDK 36 interface suites including draft labels and layout, 21 manifest and eight DEX rejection checks. The Android UI was in the working tree during this build. Six Python guard tests passed. Test APK compilation and verification establish no device outcome.

| Acceptance | Status |
| --- | --- |
| Closed source, typed proposal and exact disclosure | Host-tested. Reject a changed purpose, date, duration, revision, destination or extra package. |
| Consent and one approval, Stop and both deadlines | Host-tested. No write before approval or after expiry. Test both actual waits on Android. |
| Empty to one exact read-only draft | Host-tested. Match the complete UTC interval, root, both labels, geometry and exactly one revision. Interrupted post-dispatch reads remain unverified. |
| Android controls and receipt | Pending. Run the launcher with default and changed fields, tampering, protected content and interruption, then the switch regression on the authorized offline API 36 profile. |

## Migration baseline · 2026-12-28

**Host-tested.** Source revision `68f757c` passed the offline build and checks in the matrix below. The unsigned test artifact was built locally. Removed the temporary signing key, signed copies and instrumentation scratch directory after verification. No new package was installed, launched or deployed.

**Implemented.** The single app ID is `dev.local.mobileagent`. The ordinary build and `-MobileAgent` use the same allowlisted sources. There is no production adapter or release build.

**Host-tested.** Before removing source sets, the four legacy variants passed against SDK 36 at `27cb4b1`, including 31 session, 32 planner, 110 preview, 85 Assistant and 29 two-source cases, 90 commands and the voice, disclosure and retention suites. The isolated pair passed packaging checks. The in-progress focus guard passed 42 historical Python tests and was committed separately as `354a10a`. No tracked edits were discarded.

**Synthetic-only.** The legacy Preview profile was stopped and removed without installation after guest startup errors. It did not establish Android 16 post-summary recreation. Prior evidence for Dayplan and Assistant is preserved in Git and does not qualify the new package.

## Deletion map and dependency audit

**Implemented.** Paths below are relative to `app/src` unless prefixed with `tools/` or `docs/`. All four old variants were reachable. No source set was classified as dead solely by age. Separate owner definitions supplied a single package per variant. The old build, manifest rules, signer, test driver and instrumentation referenced those variants. All were migrated together. Local `build/` outputs and ignored configuration are outside the source list.

| File or group | Dependency and reason for removal | Reusable behavior and replacement | Test evidence before pruning |
| --- | --- | --- | --- |
| main/kotlin/dev/local/packlist/{Session,GrantWindow,GuardedActivity,BackStop,MainActivity}.kt | Packing UI and checklist state used shared grants, window and gesture checks | ReviewDeadline, AgentController, SafetyActivity and BackStop | Host-tested rollback, grants, intervention, SDK Back callbacks |
| main/kotlin/dev/local/packlist/{AppCatalog,Itinerary,TimeBudget,PlannerActivity,HandlerPolicy,Handoff,IntentGateway,ConnectionChecks}.kt | Itinerary, package resolver and AppFunctions probes depended on catalog, grants and recipient-specific payloads | Typed registry, uncertainty after dispatch, return without confirmation. Removed real recipients and their integration code | Host-tested changed payload, uncertain dispatch and return |
| main/kotlin/dev/local/packlist/LocalCommands.kt and voice/VoiceActivity.kt | Vocabulary and Android speech adapter depended on itinerary, window helpers and permission | VoiceProvider and VoiceSession retain interruption, consumption and release rules with no engine | Host-tested fake permission, expiry and teardown |
| agent/ manifest, Owner, AgentPreviewActivity, AgentSession, ReadBackFrame | Checkbox and summary navigation depended on shared guards and packlist identity | Typed snapshots, immutable revisions, ticket identity, one-shot layout and exact verification | Host-tested controller and pre-draw tests |
| assistant/ manifest, Owner, AssistantActivity, ReviewActivity, core/{ComparisonEntry,TimeBlockEntry,EntryLifetime,LocalPlanner,RequestInterpreter,ComparisonDisclosure,OfferReview,TaskSession} | Sample laptop, event and reply flows shared grants, demo facts, disclosure and duplicate controller | One AgentController, typed proposal validation, reference identity and bounded grants. No provider payload or data keypad retained | Host-tested malformed proposals, same-value replacement, stale approval and Stop |
| fixture/{sender,receiver,tests}, tools/build-fixtures.ps1 | FixtureCatalog, FixturePolicy and SenderTest referenced itinerary templates. DraftActivity, DraftFields, SafetyDialog, DraftFieldsTest and manifests exercised the removed recipient | No cross-app fixture. Only typed simulated outcome checks retained | Host-tested old pair build and new return semantics |
| test/.../packlist/{Session,Planner,Voice,AgentSession}Test, assistantTest/.../{Disclosure,Lifetime,OfferReview,Request,TaskSession}Test | Assertions on removed tasks and parsers | ControllerTest and RuntimeTest | Host-tested before deletion |
| platformTest/.../packlist/{BackStop,ReadBackFrame,ConnectionChecks}Test | Back, frame and AppFunctions SDK dependencies | Migrated Back and frame cases plus SdkTest. No AppFunctions probe | Host-tested SDK interfaces |
| androidTest/.../packlist/test/SafetyChecks.java and old emulator suites | Old activities, demo IDs, receiver, voice and task restoration commands | New owned-widget instrumentation plus read-only preflight with preserved focus, offline and hash guards | Test APK compiled and verified. Python preflight host-tested. Instrumentation execution pending |
| docs/assistant-plan.md and demo instructions | Obsolete multi-demo roadmap | mobile-agent-architecture.md, scope.md and this matrix | Reviewed against build inputs |

**Host-tested.** With old sources still present, the new isolated build passed 118 controller cases, runtime and simulated voice tests, SDK interfaces, 21 compiled-manifest mutations and eight DEX isolation mutations. Early tests caught a duplicate cancellation overwriting UNVERIFIED. The first runner build caught two old target references. Both were corrected and the affected checks rerun.

## Post-pruning matrix

**Implemented.** Extraction commit `2d0a0c1` preceded removal of 56 tracked legacy files in `10ab74d`. The replacement package is deliberately isolated. The legacy source sets and command suites are no longer supported.

| Area | Status | Evidence or gap |
| --- | --- | --- |
| Offline Android build | Host-tested | Windows, SDK Platform 36, Build Tools 36.0.0. The default build passed again after pruning, with the same 21 negative manifest and eight DEX checks. |
| Local one-step controller | Host-tested | 123 cases. Includes the production local planner and registry on a synthetic provider, cached observations, changed target or revision, changed payload, single-use approval, stale callbacks, model capability loss, protected windows and separate deadlines. |
| Platform interfaces | Host-tested | Back registration, stale events and release, one-shot pre-draw, SDK method signatures for visibility, lifecycle, clock, permission and lock checks. |
| Owned widget tests | Implemented | 12 instrumentation scenarios compiled, test-only target and signatures verified. Focus callback is simulated. No device execution. |
| Instrumentation-tested | Remaining risk | No runtime pass for this package. Executing it requires an approved synthetic profile and both signed APKs. |
| Emulator-tested | Remaining risk | Four Python tests passed with mock metadata. No new-package emulator suite or installation. |
| Provider and voice boundaries | Synthetic-only | Closed proposals and injected voice callbacks. Revoked offline support, Stop during release and release failure blocked delivery. No installed model, authenticated partner, speech engine or duplex evidence. |
| Resource response | Synthetic-only | Four modes exercised with injected conditions. Android uses a fixed guided profile. Real telemetry and performance qualification remain open. |
| External outcomes | Not implemented | No external adapters registered. A synthetic dispatch or return cannot establish an external effect. |
| Hardware and distribution | Remaining risk | No hardware compatibility, Play review, release signing or deployment evidence. |

**Historical gap.** At migration, independent verification required explicit approval for a new disposable offline profile and the mobile-agent app and test runner. Confirm metadata and exact APK identities before starting any tests. Test the owned widget, Stop, refusal and read-back scenarios first. Treat callback simulation separately from actual system focus, process restoration and delivered obscuration flags.

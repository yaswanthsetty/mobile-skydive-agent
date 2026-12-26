# Mobile agent progress and acceptance criteria

No phase has passed device acceptance. The report is a source of product goals. Its architecture, timelines and benchmark claims are not acceptance evidence. See [policy and API checks](scope.md).

## Verified milestones

| Commit | Evidence | Limits |
| --- | --- | --- |
| `24bc5e0`, `6f6df77`, `0b48eb2` | Original Kotlin checklist. 13 JVM cases, unsigned APK, build and policy notes. | Owned panel only. |
| `72fbc68` | 13 more JVM cases for planning, exact grants, dispatch, stale state, expiry, recipient changes and ambiguous returns. | Fake clock and gateway. |
| `bb262dd` | 26 JVM cases. Android UI and adapters compiled. Inspected launcher, both activities, DEX and three package declarations. | No Maps search or Calendar save tested. |

## Phase 1 · Local planning and scoped actions

- [x] Preserve the original packing session. Re-read the owned widget tree after each click, verify exactly one expected change and halt on mismatch.
- [x] Generate a timed plan from one to five ordered stops. Reject duplicate stops, invalid buffers, overnight plans and ambiguous local time changes.
- [x] Show a single destination, package and outbound fields. Require fresh consent, one exact allowlist grant and a separate approval. Re-resolve the component and installation identity. Never fall back to an implicit chooser.
- [x] Do not infer a saved event or successful search from launch. Recognize only a matching calendar result shape as an app report. Never retry or perform a follow-up based on it.
- [ ] Verify Android interaction on authorized API 34 and 36 devices. Test interruption, obscured touches, lock, rotation, protected views, timeouts, missing handlers, actual field mapping and canceled results. Check outcomes independently with synthetic data.
- [ ] Verify the build using API 36 compile stubs. Match the distribution target and review policy again before considering release.
- [ ] Optional model proposal path must reject unexpected fields, refusals and stale state. No model is authorized to execute a request or extend the allowlist. Live evaluation needs provider and data authorization.

## Phase 2 · Observation and voice

- [x] Observe only a consented owned panel. Bound observation time, discard duplicates and stale events, clear transient state on Stop or surface loss. Guide checks current row state on manual events and every 300 ms. No recording or screen stream.
- [ ] Exercise interruption and command validation with synthetic input. No speech may approve an action. Actual voice needs a trusted offline path, explicit microphone consent, a compatible language pack and device validation.
- [ ] Assess whether a supported task actually needs visual fallback. Before any stream, require separate capture consent, least scope, revocation, foreground disclosure, bounded queues and no frames after Stop. No approval for a backend, transmission or external account.

## Phase 3 · Guide and hardening

- [x] Implement a highlight in an owned view without synthesizing clicks. Advance only on matching user changes. Exit on ambiguity or override.
- [ ] Verify actual overlay placement, removal, touch routing and Stop visibility on a device.
- [ ] Audit the packaged permission and visibility surface on every build. Verify failure cases as well as success. Any cross-app overlay needs a separate policy and consent review.

## Phase 4 · Optional integrations

- [ ] Evaluate a local constrained command route. Keep all proposals subject to the same review and stop rules.
- [ ] Check AppFunctions support, caller eligibility and availability on API 36 before using a cooperating app. No generic cross-app interaction, OS protection bypass or credential collection.

## Constraints

Local PowerShell, JDK 21, Kotlin 1.9.24, Android 35 stubs and Build Tools 35.0.1 are present. No SDK installation, device access, signing, deployment or external account use except the authorized repository. The default app has no network, microphone, calendar, location, accessibility or system overlay permission. Retain no raw observations, external response payloads or action history on disk.

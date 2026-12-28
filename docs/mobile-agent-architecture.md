# Mobile Agent architecture

**Implemented.** One source root, `app/src/main/kotlin/dev/local/mobileagent`, contains platform-independent Kotlin and an Android Views adapter. The controller owns session state. Android callbacks run on the UI thread. No background executor or service participates.

| Boundary | Responsibility | Evidence |
| --- | --- | --- |
| `perception` | Metadata before content. An owned observation carries package, owner, window safety, root identity, revision, screen, known roles, label IDs, node identities, geometry and interaction state. The node list is defensively copied. | Host-tested |
| `reasoning` | A bounded request, snapshot, schema and capabilities produce a closed step, clarification or refusal. The validator accepts only the requested Highlight action. An optional field decoder rejects extra keys and unknown values. | Host-tested |
| `core` | ReviewDeadline, AgentSession, ApprovalGate, SafetyGate, AgentController and ResultVerifier enforce one run and one ticket. The app, operation and display text are derived locally. | Host-tested |
| `actions` | The registry resolves one typed click. Read, scroll, Back, open and registered-action descriptors are expressible but have no registered executor. Human Back handling is separate. | Synthetic-only |
| `ui` | AgentActivity opens ReviewActivity explicitly. SafetyActivity handles the window and Stop. OwnedPanel maps two exact widgets to immutable observations. ReadBackFrame runs once after layout. | Implemented |
| `runtime` | CapabilityProbe provides inputs to ResourceGovernor. Mode decisions include reasons. Severe heat, critical memory, interruption or a missing source disable a run. Missing model or unknown resources select guided mode. Lesser pressure or missing speech or capture selects reduced mode when otherwise qualified. | Host-tested |
| `voice` | VoiceProvider describes permission, offline availability, recognition, synthesis, interruption and release. VoiceSession bounds a turn to 12 seconds, checks liveness before opening a result and consumes callbacks once. | Synthetic-only |

## Decision sequence

1. **Implemented.** The first selection starts setup. Both selections must arrive within 60 seconds. Preparation consumes them. Unknown ownership, hidden Stop, unsupported windows, lock and sensitive or secure surfaces fail admission.
2. **Implemented.** The planner receives a typed snapshot. Local validation and a second observation must agree before issuing a review. A ticket binds one run to the immutable source and click. The disclosure states the operation, panel and package. Review has its own 60-second deadline.
3. **Implemented.** The user approves once. The controller consumes the ticket before calling adapters, checks the exact visible review and observes again. A different revision, identity, payload or geometry cancels the action. Reentrant and stale calls cannot issue another operation.
4. **Implemented.** After a local dispatch the controller waits for a one-shot pre-draw. Verification requires the same root and node identities, unchanged Reference and an off-to-on transition with one revision increment. A status label never supplies the proof.
5. **Implemented.** Stop and rejection clear run authority. A failure before dispatch produces `STOPPED`. Failure after an attempted effect produces `UNVERIFIED`. A matched local result produces `VERIFIED_LOCAL`. The controller can distinguish `EXTERNAL_DISPATCHED` and `EXTERNAL_RESULT_UNVERIFIED` in host simulations. There is no verified external status.

## Integration limits

**Not implemented.** ModelProvider and CooperatingSourceProvider have no live adapters. The app instantiates LocalProposalProvider with a guided profile. No data is sent to another app or a provider. No capability fallback starts a download, network request or speech session.

**Remaining risk.** The contracts depend on trusted in-process adapters, correct window signals and serialized callbacks. They are not an isolation sandbox. An Android test run is needed to assess layout timing, label exposure and actual interruption behavior. No hardware latency, thermal or recognition measurements exist.

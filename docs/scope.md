# Scope and operating limits

**Implemented.** The only app is `dev.local.mobileagent`. Its manifest contains an exported launcher and a private review activity. No queries, permissions, services or providers are declared. Backup and cleartext traffic are disabled. The launcher does not accept task data from an incoming intent.

**Synthetic-only.** The user supplies grants through two separate controls on a local test panel. The registered action toggles one owned switch. A reference label provides an independent check for unexpected change. The grant covers no other package. The app does not request input from another app or process free-form text.

**Implemented.** Stop, Back during a run, manual intervention, focus loss, pause, incoming activity intent, unsafe window and elapsed deadlines invalidate authority. The activity rejects obscured and multi-pointer touches. It does not attempt to reveal protected content. A manual tap may change the switch independently. Stop clears authority, not the switch.

**Host-tested.** Tests inject changed identities, revisions, malformed proposals, missing capabilities, clock faults, cancellation, uncertain dispatch and read-back failures. The SDK tests check interface compatibility against platform 36. They do not exercise Android's window manager.

**Not implemented.** There is no authenticated cooperating source, live model, device telemetry integration, recognition or synthesis engine, screen projection, external handoff, secure data store or release process. The voice and runtime contracts are exercised with synthetic inputs. The application uses a fixed guided capability profile. No external success can be confirmed.

**Remaining risk.** Instrumentation and emulator acceptance are open for this package. In particular, actual touch delivery, focus transitions, font scaling, accessibility behavior, lifecycle recovery and real-time device behavior remain unverified. The app has no Play approval or device-compatibility claim. Do not transfer results from historical packages.

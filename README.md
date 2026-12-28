# Mobile Agent

**Implemented · Synthetic-only.** One offline Android app demonstrates a single approved action on its own test panel. The Kotlin controller checks the source, grants, deadline and proposed change, then verifies the result from a fresh widget observation. No model or external app is required.

## How the slice works

**Implemented.** Choose **Open test panel** and read the operation and destination. Select **I consent to one action** and **Allow only dev.local.mobileagent**. Choose **Review action**, then **Approve once · Turn on Highlight**. Setup and review have separate 60-second limits. Stop cancels the run and clears both grants. A manual change also cancels a pending review.

**Synthetic-only.** A successful read-back requires Highlight to switch from off to on, exactly one revision increment and an unchanged Reference label. A completed click cannot be undone by Stop. An uncertain result is never retried automatically.

## Offline build

**Host-tested.** Use PowerShell 7, an installed JDK with the Java 11 compiler target, the Kotlin JVM compiler and standard library, Android SDK Platform 36, Build Tools 36.0.0 and Python 3. Set `JAVA_HOME`, `KOTLIN_HOME` and `ANDROID_HOME` to those installations. Run sequentially from the repository root.

```powershell
.\build.ps1 -TestOnly
python .\tools\test-emulator-check.py
.\build.ps1
git diff --check
```

**Implemented.** The default build and `-MobileAgent` produce the same unsigned `build/mobile-agent-unsigned.apk`. The full build includes the host and Android SDK-interface suites, manifest mutation checks, DEX isolation, alignment and launcher verification. It does not install anything. SDK levels are min 34 and compile/target 36.

**Host-tested.** These optional commands make disposable local test copies under `build/mobile-check/` and verify the runner. They do not run instrumentation.

```powershell
.\tools\sign-emulator.ps1
.\tools\build-instrumentation.ps1
```

**Not implemented.** There is no general app control, capture, speech engine, external recipient, model SDK, network access or persistent task history. The app declares no permissions and no package queries.

**Remaining risk.** The new package has no emulator or physical-device results. See the [architecture](docs/mobile-agent-architecture.md), [boundaries](docs/scope.md) and [evidence and gaps](docs/progress.md).

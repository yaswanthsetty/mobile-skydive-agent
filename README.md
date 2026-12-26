# Packlist Lab

A small Android-first Kotlin agent that operates a three-item packing list inside its own activity. It exercises the first phase of a mobile agent loop with two fixed tasks. There is no Skydive parity claim.

**Pack missing items** checks Water, Map and Torch in order, skipping anything already packed. **Review and clear** asks before removing each checkmark. You can edit the list manually while idle. Changes live only in the activity.

## Build and test offline

Use PowerShell 7 on Windows. Point the variables below to **existing** tool directories. No package manager, Gradle sync, SDK manager, API key, account, device or network connection is required.

| Prerequisite | Tested configuration |
| --- | --- |
| `JAVA_HOME` | JDK 21.0.5, Android Studio's `jbr` directory |
| `KOTLIN_HOME` | Kotlin 1.9.24, Android Studio's `plugins\Kotlin\kotlinc` directory containing `lib\kotlin-compiler.jar` and `lib\kotlin-stdlib.jar` |
| `ANDROID_HOME` for packaging | Android SDK with platform 35 and Build Tools 35.0.1 (AAPT2, D8 and zipalign) |

From the project root, run the commands below. The script also accepts `-Jdk`, `-Kotlin`, `-Sdk` and `-BuildTools` overrides. Use absolute paths.

```powershell
.\build.ps1 -TestOnly
.\build.ps1
```

The first command runs [JVM tests](app/src/test/kotlin/dev/local/packlist/SessionTest.kt) with a fake panel and clock. The full build repeats them, compiles the Android code, packages `build/packlist-unsigned.apk` and checks alignment, target SDK, launcher and absence of requested permissions. It uses the installed tools directly. There is no Gradle wrapper or dependency resolution step.

**Android 14+ (API 34)** is required for the sensitivity checks. The [manifest](app/src/main/AndroidManifest.xml) declares target 36. The local build compiles against API 35 stubs. A target declaration alone does not establish Android 16 compatibility or Play readiness. The APK is unsigned. Signing, installation and device testing are separate work.

## How a run works

1. Check **I consent to one run** and **Allow only Packlist Lab**. Both start unchecked. The only admissible package is `dev.local.packlist`. No other app, including a bank, authenticator or password manager, can be selected or inspected.
2. Select a task. The [session](app/src/main/kotlin/dev/local/packlist/Session.kt) checks the environment before reading any rows. The [Android adapter](app/src/main/kotlin/dev/local/packlist/MainActivity.kt) reads the three known checkbox objects in order. Only item identifiers and checked states reach the planner.
3. The next action appears above the list. Packing proceeds one item every 1.5 seconds. Clearing waits for a distinct **Uncheck** tap naming the item. Approval applies to the displayed action and observed list only. Stop declines the rest.
4. Before each click the session checks the environment and compares the full list to its prior observation. After the click it immediately reads the list again. Only the expected single change counts as success. A failed click, stale state, missing row, exception or uncertain result ends the session without retry. Already completed changes remain.
5. The fixed **Stop** button, a touch outside review, a key press, scrolling, focus loss or pause cancels pending work. The first interrupting tap is consumed to prevent accidental taps on revealed controls. Tap again to edit manually. Runs expire after 60 seconds, including review time. Every subsequent run requires both grants again.

## Boundaries

- The adapter rejects a locked or noninteractive device, an unfocused or multi-window activity, a secure window, sensitive or unexpected rows and a missing or clipped Stop button. Obscured touch events cancel. These are local checks on this activity. They cannot classify arbitrary screens or guarantee detection of every overlay.
- Manual override works for events delivered to the activity. Stop cancels future work. It cannot undo a synchronous click already in progress. Verification checks local widget state only.
- No text entry, credential handling, screenshot fallback, arbitrary gestures, accessibility service, overlay, background worker, microphone, persistent action history, model call or network permission. There is no general-purpose command parser. The only destructive example is clearing a local checkmark. Sending, purchasing, deleting files and security changes have no execution path.
- The JVM suite covers the state machine. Android input routing, layout, focus, lock behavior and real widget execution still need device validation. See the [manual checks and phased roadmap](docs/scope.md).

Build outputs and local configuration are ignored by Git. Keep signing files, tokens and local paths outside version control.

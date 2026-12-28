"""Read-only preflight for a separately authorized synthetic profile. No app launch or input."""
import argparse
import hashlib
import os
import re
import subprocess
from pathlib import Path

PKG = "dev.local.mobileagent"
FIXTURE_HOME = "com.google.android.apps.nexuslauncher"
COPIES = Path(__file__).resolve().parents[1] / "build" / "mobile-check"


def require(condition, message):
    if not condition:
        raise RuntimeError(message)


def focused_window(focus, packages):
    require(focus.count("mCurrentFocus=") == 1, "Ambiguous focus report")
    matches = re.findall(r"mCurrentFocus=(Window\{[a-fA-F0-9]+ u\d+ ([a-zA-Z0-9_.$]+)/[a-zA-Z0-9_.$]+\})", focus)
    require(len(matches) == 1 and matches[0][1] in packages, "Unexpected focused window")
    return matches[0][0]


def require_home_activity(window):
    require(" u0 " + FIXTURE_HOME + "/" in window and
            window.split("/", 1)[1] in (".NexusLauncherActivity}", FIXTURE_HOME + ".NexusLauncherActivity}"),
            "Unexpected launcher activity or user")


def require_agent_start(shell):
    require(shell("getprop ro.build.version.sdk") in ("34", "36") and
            shell("getprop sys.boot_completed") == "1", "Unexpected or unready image")
    window = focused_window(shell("dumpsys window | grep mCurrentFocus"), (FIXTURE_HOME, PKG))
    if " " + FIXTURE_HOME + "/" in window:
        require_home_activity(window)
    else:
        require(" u0 " + PKG + "/" in window and
                window.split("/", 1)[1] in tuple(prefix + name + "}" for prefix in ("", PKG)
                                                 for name in (".ui.AgentActivity", ".ui.ReviewActivity")),
                "Unexpected activity or user")


def check_apk(shell, package, filename, test_only=False):
    local = COPIES / filename
    require(local.is_file(), "Missing local signed copy")
    match = re.fullmatch(r"package:(/data/app/[A-Za-z0-9_./=~+-]+/base\.apk)", shell("pm path " + package))
    require(match is not None and ".." not in match[1].split("/"), "Ambiguous or missing APK")
    path = match[1]
    require(shell("sha256sum " + path).split() == [hashlib.sha256(local.read_bytes()).hexdigest(), path],
            "Installed copy differs")
    flags = shell("dumpsys package " + package + " | grep pkgFlags=")
    require("HAS_CODE" in flags.split() and ("TEST_ONLY" in flags.split()) == test_only,
            "Unexpected package flags")


def preflight(run, profile):
    def shell(cmd):
        return run("shell", cmd)

    path = run("emu", "avd", "path").splitlines()
    require(path and profile.is_absolute() and profile.is_dir() and
            Path(path[0]).resolve() == profile.resolve(), "Unexpected emulator profile")
    require(shell("getprop ro.boot.qemu") == "1" and shell("am get-current-user") == "0", "Wrong device or user")
    require_agent_start(shell)
    require(shell("settings get global airplane_mode_on") == "1" and
            shell("settings get global wifi_on") == "0" and shell("settings get global mobile_data") == "0"
            and not shell("ip route") and not shell("ip -6 route show default"), "Expected offline guest")
    check_apk(shell, PKG, "mobile-agent-emulator.apk")
    check_apk(shell, PKG + ".test", "safety-tests.apk", test_only=True)
    require("android.permission.RECORD_AUDIO: granted=true" not in shell("dumpsys package " + PKG),
            "Unexpected microphone access")
    require(shell("pm list instrumentation " + PKG) ==
            f"instrumentation:{PKG}.test/.SafetyChecks (target={PKG})", "Unexpected instrumentation")
    require_agent_start(shell)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--profile", required=True, type=Path)
    args = parser.parse_args()
    require(re.fullmatch(r"emulator-[0-9]+", args.serial), "Only a disposable emulator is supported")
    adb = Path(os.environ["ANDROID_HOME"]) / "platform-tools" / "adb.exe"

    def run(*parts):
        result = subprocess.run([adb, "-s", args.serial, *parts], capture_output=True, timeout=25)
        require(result.returncode == 0, "ADB command failed")
        return result.stdout.decode("utf8", errors="strict").strip()

    preflight(run, args.profile)
    print("PASS metadata preflight only. No tests launched.")


if __name__ == "__main__":
    main()

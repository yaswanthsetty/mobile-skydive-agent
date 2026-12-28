"""Black-box checks for a disposable offline Android emulator. No installation or grants."""
import argparse
import hashlib
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from datetime import datetime
from pathlib import Path

SENDER = "dev.local.dayplan.sender"
RECEIVER = "dev.local.dayplan.receiver"
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--serial", required=True)
parser.add_argument("--profile", required=True, type=Path, help="Expected isolated emulator data path")
parser.add_argument("suite", choices=["packing", "guide", "timeout", "plan", "handoff", "voice",
                                      "privacy", "clipped", "maps-return", "calendar-return",
                                      "review-timeout", "interrupt", "sleep", "required",
                                      "clipped-plan", "back-gesture", "outline", "safety", "contracts",
                                      "voice-results", "large-text", "split", "stale-window",
                                      "fixture", "fixture-interrupt", "fixture-unavailable", "fixture-plan",
                                      "fixture-dialog", "grant-timeout", "sleep-review", "lock", "budget",
                                      "agent", "agent-ui", "agent-timeout", "agent-lock", "agent-sleep-review",
                                      "agent-compact", "agent-summary", "agent-trip", "agent-trip-timeout",
                                      "agent-trip-interrupt", "agent-split", "agent-labels",
                                      "agent-trip-grant-timeout", "agent-trip-grant-interrupt",
                                      "agent-trip-restart", "agent-trip-recreate", "agent-summary-recreate",
                                      "assistant", "assistant-timeout", "assistant-interrupt", "assistant-compare",
                                      "assistant-retention", "assistant-block", "assistant-block-interrupt",
                                      "assistant-grant-timeout"])
parser.add_argument("--account-free", action="store_true",
                    help="Confirm a disposable profile with no accounts for offline return tests")
args = parser.parse_args()
isolated = args.suite.startswith("fixture")
agent = args.suite.startswith("agent")
assistant = args.suite.startswith("assistant")
lock_review = args.suite in ("sleep-review", "lock", "agent-lock", "agent-sleep-review")
if lock_review and not args.account_free:
    parser.error("Review interruption requires an isolated --account-free fixture")
if isolated and not args.account_free:
    parser.error("Synthetic cross-app testing requires the isolated --account-free fixture")
PKG = SENDER if isolated else "dev.local.packlist"
if assistant:
    PKG = "dev.local.assistant"
LAUNCHER = ("am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER "
            f"-n {PKG}/dev.local.packlist.PlannerActivity")
if agent:
    LAUNCHER = LAUNCHER.replace(".PlannerActivity", ".agent.PreviewLauncher")
if assistant:
    LAUNCHER = LAUNCHER.replace("dev.local.packlist.PlannerActivity", ".AssistantActivity")
if args.suite.endswith("-return") and not args.account_free:
    parser.error("Return tests open the named app. Confirm an isolated fixture with --account-free")
if args.suite == "outline" and not args.account_free:
    parser.error("Outline rendering checks require an isolated --account-free fixture")
if not re.fullmatch(r"emulator-[0-9]+", args.serial):
    parser.error("Only local Android emulators are supported")
adb = Path(os.environ["ANDROID_HOME"]) / "platform-tools" / "adb.exe"


def require(condition, message):
    if not condition:
        raise RuntimeError(message)


def run(*parts):
    result = subprocess.run([adb, "-s", args.serial, *parts], capture_output=True, timeout=25)
    require(result.returncode == 0, "ADB command failed")
    return result.stdout.decode("utf8", errors="replace").strip()


def shell(cmd):
    return run("shell", cmd)


def check_apk(package, filename, *, test_only=False):
    # A matching package or runner name can still refer to an earlier build.
    local = Path(__file__).resolve().parents[1] / "build" / "emulator-check" / filename
    require(local.is_file(), "Missing local signed " + filename)
    path = re.fullmatch(r"package:(/data/app/[A-Za-z0-9_./=~+-]+/base\.apk)", shell("pm path " + package))
    require(path is not None and ".." not in path.group(1).split("/"), "Ambiguous or missing " + filename)
    remote = path.group(1)
    digest = shell("sha256sum " + remote).split()
    require(digest == [hashlib.sha256(local.read_bytes()).hexdigest(), remote],
            "Installed copy does not match " + filename)
    if test_only:
        flags = shell("dumpsys package " + package + " | grep pkgFlags=")
        require("TEST_ONLY" in flags.split(), "Expected a test-only copy of " + filename)


def check_target():
    path = Path(run("emu", "avd", "path").splitlines()[0])
    require(path.resolve() == args.profile.resolve(), "Emulator identity changed")
    require(shell("getprop ro.boot.qemu") == "1", "Physical devices excluded")
    if agent or assistant or isolated:
        require(shell("am get-current-user") == "0", "Unexpected preview user")
    if assistant:
        require(shell("getprop ro.build.version.sdk") == "36" and shell("getprop sys.boot_completed") == "1",
                "Expected a ready API 36 assistant fixture")
    require(shell("settings get global airplane_mode_on") == "1", "Require offline test session")
    require(shell("settings get global wifi_on") == "0", "Turn off guest Wi-Fi before testing")
    require(shell("settings get global mobile_data") == "0" and not shell("ip route"),
            "Require guest mobile data off and no IPv4 network route")
    require(not shell("ip -6 route show default"), "Unexpected IPv6 default route")
    package = shell("dumpsys package " + PKG)
    require("Package [" + PKG + "]" in package, "Dayplan installation not found")
    require("android.permission.RECORD_AUDIO: granted=true" not in package,
            "Refusing to run with microphone access")
    if agent:
        check_apk(PKG, "agent-preview-emulator.apk")
    if assistant:
        check_apk(PKG, "assistant-emulator.apk")
    if PKG == SENDER:
        for role, name in (("sender", SENDER), ("receiver", RECEIVER)):
            check_apk(name, f"fixture-{role}.apk", test_only=True)


def launch():
    check_target()
    # Refuse a bad rotation fixture before entering or arming the preview.
    # The interrupted review checks again immediately before sending Home.
    if args.suite == "agent-trip-interrupt":
        require(shell("wm user-rotation") == "lock 0", "Expected locked portrait fixture")
    if agent:
        require_agent_start()
    # Each independent suite needs a fresh Dayplan root. Launcher semantics
    # can instead restore a receiver left on top of a previous test's task.
    shell(LAUNCHER + " -S -f 0x14200000")
    read(preview_launcher=agent or assistant)
    if assistant:
        find("Offline · Local drafts only")
        return
    if agent:
        press("Enter preview")
        find("Review one click")
    else:
        find("Build an outing")


def sleep_armed_review():
    check_target()
    require(shell("am get-current-user") == "0", "Unexpected test user")
    window = focused_window(shell("dumpsys window | grep mCurrentFocus"), (PKG,))
    expected = (".agent.AgentPreviewActivity" if agent else ".PlannerActivity") + "}"
    require(window.split("/", 1)[1] in (expected, PKG + expected) and
            " u0 " in window, "Expected foreground review activity")
    shell(guarded_input("input keyevent KEYCODE_SLEEP", window))


COMPLETION_PREFIXES = ("INSTRUMENTATION_RESULT:", "INSTRUMENTATION_CODE:",
                       "INSTRUMENTATION_FAILED:", "INSTRUMENTATION_ABORTED:")


def review_interruption(command):
    # Require a live marker from this run. No unlock, wake, device lock
    # configuration, screen dump or fallback input on error.
    import threading
    with subprocess.Popen(command, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL) as process:
        timer = threading.Timer(85, process.kill)
        timer.start()
        try:
            armed = False
            lines = []
            for raw in process.stdout:
                line = raw.decode("utf8", errors="replace").strip()
                if line == "INSTRUMENTATION_STATUS: phase=LOCK_READY":
                    require(not armed and not lines, "Repeated or late review marker")
                    armed = True
                    sleep_armed_review()
                elif line.startswith(COMPLETION_PREFIXES):
                    lines.append(line)
            require(process.wait() == 0 and armed, "Missing live review marker")
            return lines
        finally:
            timer.cancel()
            if process.poll() is None:
                process.kill()


def check_completion(lines, summary):
    # Require a single, ordered result. A matching line cannot override an
    # earlier failure or a second completion. Never echo raw runner output.
    markers = [line.strip() for line in lines if line.strip().startswith(COMPLETION_PREFIXES)]
    if (len(markers) == 2 and markers[1] == "INSTRUMENTATION_CODE: 0" and
            re.fullmatch(r"INSTRUMENTATION_RESULT: summary=FAIL [A-Z_]+ no focus", markers[0])):
        raise RuntimeError("Test activity did not gain focus. Check the offline fixture before rerunning.")
    require(markers == ["INSTRUMENTATION_RESULT: summary=" + summary, "INSTRUMENTATION_CODE: -1"],
            "Missing, conflicting or unsuccessful instrumentation completion")


def instrumentation():
    # Do not launch the black-box tests or use uiautomator during these cases.
    check_target()
    check_apk("dev.local.packlist.test", "safety-tests.apk", test_only=True)
    component = "dev.local.packlist.test/.SafetyChecks"
    registered = shell("pm list instrumentation " + PKG).splitlines()
    require(registered == [f"instrumentation:{component} (target={PKG})"],
            "Expected the dedicated test-only APK targeting Dayplan")
    summary = {"lock": "PASS lock revoked armed review without dispatch",
               "agent-lock": "PASS agent-lock revoked armed review without dispatch",
               "agent-sleep-review": "PASS agent-sleep-review revoked armed review without dispatch",
               "agent": "PASS 14 owned Agent Preview checks",
               "agent-summary": "PASS 15 trip summary checks",
               "agent-labels": "PASS 7 preview accessibility checks",
               "agent-split": "PASS trip approval revoked and split preview entry refused",
               "agent-compact": "PASS compact Agent Preview refused clipped screen",
               "sleep-review": "PASS sleep-review revoked armed review without dispatch",
               "safety": "PASS 26 synthetic safety checks",
               "budget": "PASS 8 budget control checks",
               "split": "PASS split revoked review and refused new work",
               "contracts": "PASS 12 intercepted handoff contracts",
               "voice-results": "PASS 4 intercepted voice results"}[args.suite]
    command = [adb, "-s", args.serial, "shell", "am", "instrument", "-w", "-r",
               "-e", "suite", args.suite, component]
    if agent:
        require_agent_start()
    if lock_review:
        lines = review_interruption(command)
    else:
        result = subprocess.run(command, capture_output=True, timeout=120)
        require(result.returncode == 0, "Instrumentation command failed")
        lines = result.stdout.decode("utf8", errors="replace").splitlines()
    check_completion(lines, summary)
    check_target()
    print(summary)


nodes = []
observed_window = None


def guarded_input(command, window=None):
    # Use the observed window token as well as its package. Check inside
    # the guest for each tap, including the middle of a sequence. Motion
    # batches belonging to one gesture share a check at the start of the batch.
    expected = observed_window if window is None else window
    require(expected and re.fullmatch(r"Window\{[a-fA-F0-9]+ u\d+ [a-zA-Z0-9_.$]+/[a-zA-Z0-9_.$]+\}",
                                      expected), "Missing or ambiguous window identity")
    return ("dumpsys window | grep mCurrentFocus | grep -Fq '" + expected +
            "' || exit 1; " + command + " || exit 1")


def focused_window(focus, packages):
    require(focus.count("mCurrentFocus=") == 1, "Ambiguous focus report")
    matches = re.findall(r"mCurrentFocus=(Window\{[a-fA-F0-9]+ u\d+ ([a-zA-Z0-9_.$]+)/[a-zA-Z0-9_.$]+\})", focus)
    require(len(matches) == 1 and matches[0][1] in packages, "Unexpected focused window")
    return matches[0][0]


def preview_labels(root, window):
    # Dropping every node without text first would hide extra controls.
    labels = []
    for node in root.iter("node"):
        require(node.get("package") == PKG, "Unexpected preview owner")
        require(node.get("content-desc") == "" and node.get("long-clickable") == "false",
                "Unexpected preview description or long press")
        if node.get("text"):
            labels.append(node.attrib)
        else:
            require(node.get("clickable") == "false" and node.get("checkable") == "false",
                    "Unlabeled preview control")
    after = focused_window(shell("dumpsys window | grep mCurrentFocus"), (PKG,))
    require(after == window, "Preview window changed during observation")
    # Covers the launcher, partial grant selection and rotation as well as
    # the complete checklist, approval and summary snapshots.
    stops = [node for node in labels if node["text"] == "Stop"]
    require(len(stops) == 1 and stops[0].get("enabled") == "true" and
            stops[0].get("clickable") == "true" and stops[0].get("checkable") == "false",
            "Expected one enabled Stop button")
    return labels


def require_preview_window(window, launcher=False):
    expected = (".agent.PreviewLauncher" if launcher else ".agent.AgentPreviewActivity") + "}"
    if assistant:
        expected = (".AssistantActivity" if launcher else ".ReviewActivity") + "}"
    require(window and " u0 " + PKG + "/" in window and
            window.split("/", 1)[1] in (expected, PKG + expected), "Unexpected preview activity or user")


def fixture_labels(root, window, target, dialog):
    # Keep unlabeled nodes in the ownership check as well.
    labels = []
    for node in root.iter("node"):
        require(node.get("package") == target, "Unexpected owner in fixture tree")
        if node.get("text"):
            labels.append(node.attrib)
    after = focused_window(shell("dumpsys window | grep mCurrentFocus"), (target,))
    require(after == window, "Fixture window changed during observation")
    control = "Stop" if target == SENDER else ("Close test dialog" if dialog else "Cancel draft")
    exits = [n for n in labels if n["text"] == control]
    require(len(exits) == 1 and exits[0].get("enabled") == "true" and
            exits[0].get("clickable") == "true" and exits[0].get("content-desc") == "",
            "Missing or ambiguous fixture exit")
    return labels


def read(*, receiver=False, preview_launcher=False, expected_window=None, dialog=False):
    global observed_window
    observed_window = None
    nodes.clear()
    require(not receiver or PKG == SENDER, "Receiver checks require the isolated sender")
    require(not dialog or (receiver and args.suite == "fixture-dialog"), "Unexpected fixture dialog")
    target = RECEIVER if receiver else PKG
    # No screenshots or saved UI dumps. Ignore unrelated windows.
    for _ in range(8):
        focus = shell("dumpsys window | grep mCurrentFocus")
        if 'mCurrentFocus=null' in focus:
            time.sleep(.35)
            continue
        window = focused_window(focus, (target,))
        if isolated:
            components = ("dev.local.packlist.PlannerActivity",)
            if args.suite == "fixture-dialog":
                components += ("dev.local.packlist.MainActivity",)
            if receiver:
                # A dialog must never satisfy a delivery check, despite its matching package.
                activity = ".SafetyDialog" if dialog else ".DraftActivity"
                components = (activity, RECEIVER + activity)
            require(" u0 " in window and window.split("/", 1)[1][:-1] in components,
                    "Unexpected fixture activity or user")
        if agent or assistant:
            # Package alone cannot distinguish the launcher from the owned
            # review. Reject a replacement before asking for any UI data.
            require_preview_window(window, preview_launcher)
            require(expected_window is None or window == expected_window, "Preview window changed on return")
        tree = run("exec-out", "uiautomator", "dump", "/dev/tty")
        if "<hierarchy" in tree and "</hierarchy>" in tree:
            root = ET.fromstring(tree[tree.index("<hierarchy"):tree.index("</hierarchy>")+12])
            if agent or assistant:
                nodes[:] = preview_labels(root, window)
            elif isolated:
                nodes[:] = fixture_labels(root, window, target, dialog)
            else:
                nodes[:] = [n.attrib for n in root.iter("node") if n.get("package") == target and n.get("text")]
            if nodes:
                observed_window = window
                return
        time.sleep(.4)
    raise RuntimeError("No Dayplan UI tree")


def matches(text):
    return [n for n in nodes if n["text"].startswith(text)]


def find(text):
    found = [n for n in nodes if n["text"] == text] or matches(text)
    if len(found) != 1:
        raise RuntimeError(f"Expected one {text!r}, found {len(found)}")
    return found[0]


def tap(text):
    n = find(text)
    if agent or assistant:
        require(n["text"] == text, "Expected an exact preview control")
    require(n["enabled"] == "true" and n["clickable"] == "true", "Disabled control " + text)
    bounds = re.fullmatch(r"\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]", n.get("bounds", ""))
    require(bounds, "Invalid control bounds")
    left, top, right, bottom = map(int, bounds.groups())
    require(bottom-top >= 60 and right > left, "Clipped target " + text)
    return guarded_input(f"input tap {(left+right)//2} {(top+bottom)//2}")


def press(*labels, delay=.4):
    # Batch only controls on the same page that do not move between taps.
    cmd = "; ".join(tap(label) for label in labels)
    shell(cmd)
    time.sleep(delay)
    read()


def stale_window():
    # A coordinate observed on the planner is invalid in the packing activity,
    # even though both windows belong to the same application.
    original = observed_window
    old_tap = tap("Coffee ·")
    press("Open local packing")
    require(original != observed_window, "Expected a different Dayplan window")
    idle("000")
    result = subprocess.run([adb, "-s", args.serial, "shell", old_tap + "; echo sent"],
                            capture_output=True, timeout=25)
    require(result.returncode == 1 and not result.stdout.strip() and not result.stderr.strip(),
            "Old window input was not cleanly rejected")
    read()
    idle("000")
    press("Map")
    idle("010")
    print("PASS stale tap withheld and current window accepted input")


def expected_delivery(preview, two):
    # Parse what was actually shown. Compare it with the receiver's independent
    # validated read-back, including milliseconds after local offset conversion.
    title = "Coffee → Study" if two else "Coffee"
    schedule = "09:00–09:30  Coffee" + ("\n09:45–10:45  Study" if two else "")
    times = re.search(r"\nStart  ([^\n]+)\nEnd    ([^\n]+)\n", preview)
    require(times and f"Title\n{title}\n\n" in preview and f"Description\n{schedule}\n\n" in preview,
            "Incomplete template disclosure")
    start, end = [datetime.strptime(value, "%Y-%m-%d %H:%M %z") for value in times.groups()]
    require(start.strftime("%Y-%m-%d %H:%M") == "2035-01-15 09:00" and
            (end - start).total_seconds() == (6300 if two else 1800), "Incorrect preview interval")
    return (f"Test receiver · Fields verified\nNothing saved.\n\n{title}\n{schedule}\n"
            f"{int(start.timestamp()) * 1000} to {int(end.timestamp()) * 1000} ms")


CONSENT, GRANT = "I consent to this one handoff", "Allow only Test receiver for this run"
CHECK, APPROVAL = "Check app and review", "Open Test receiver once"


def fixture_review():
    require(PKG == SENDER, "Expected test sender")
    press("Review app options")
    require(not matches("Find ") and not matches("Google ") and not matches("Samsung "),
            "Ordinary destination present in isolated build")
    press("Test receiver")
    for label in (CONSENT, GRANT):
        require(find(label)["checked"] == "false", "Grant survived")
    require(not matches(APPROVAL), "Approval survived")


def fixture_arm(two):
    fixture_review()
    press(CONSENT, GRANT, CHECK, delay=1)
    find(RECEIVER + "\n" + RECEIVER + ".DraftActivity")
    expected = expected_delivery(find("Insert  content://com.android.calendar/events")["text"], two)
    check_target()
    require(find(APPROVAL)["enabled"] == "true", "Expected enabled approval")
    return expected


def fixture_delivery(two):
    expected = fixture_arm(two)
    shell(tap(APPROVAL))
    time.sleep(1.5)
    read(receiver=True)
    require(len(matches("Test receiver · Fields verified")) == 1 and
            any(n["text"] == expected for n in nodes), "Receiver did not match preview")


def fixture():
    find("Dayplan test")
    press("Coffee ·")
    fixture_review()
    press(CHECK)
    find("Both grants are required.")
    press(CONSENT, GRANT, CHECK, delay=1)
    find(APPROVAL)
    press("Stop")
    find("Stopped. No action pending.")
    print("PASS no grants refused, Stop before isolated dispatch")
    for two in (False, True):
        if two:
            press("Study ·")
        fixture_delivery(two)
        shell(tap("Cancel draft"))
        time.sleep(1)
        read()
        find("Save unverified. Check Calendar before trying again.")
        fixture_review()
        press("Stop")
        print("PASS", 2 if two else 1, "stop delivery, receiver read-back, cancellation and fresh grants")
    press("Walk ·")
    fixture_review()
    press(CONSENT, GRANT, CHECK)
    find("Stopped. App unavailable")
    print("PASS unsupported fixture data refused")


def fixture_interrupt():
    require(shell("wm user-rotation") == "lock 0", "Expected locked portrait")
    press("Coffee ·")
    for mode in ("back", "process stop", "rotation"):
        fixture_delivery(False)
        if mode == "rotation":
            try:
                shell("wm user-rotation lock 1")
                time.sleep(2)
                read()
                require(int(re.findall(r"\d+", find("Stop")["bounds"])[2]) > 1080, "No landscape layout")
                find("Build an outing")
                require(not matches("Open Test receiver") and not matches("Calendar reported"),
                        "Result or approval survived recreation")
            finally:
                shell("wm user-rotation lock 0")
                time.sleep(2)
        elif mode == "process stop":
            check_target()
            shell(guarded_input("am force-stop " + RECEIVER))
            require(not shell("pidof " + RECEIVER + " || true"), "Receiver still running")
        else:
            shell(guarded_input("input keyevent BACK"))
        time.sleep(1)
        read()
        find("Build an outing")
        if mode == "rotation":
            find("Plan locally · No app connected")
            require(not matches("Review app options"), "Plan unexpectedly restored")
            press("Coffee ·")
        else:
            find("Save unverified. Check Calendar before trying again.")
        fixture_review()
        press("Stop")
        print("PASS", mode, "cleared authority without claiming a save")


def fixture_plan():
    for label in ("Coffee ·", "Study ·", "Walk ·"):
        press(label)
    original = "09:00–09:30  Coffee\n09:45–10:45  Study\n11:00–11:30  Walk"
    find(original)
    for accept in (False, True):
        press("Fit to a time limit")
        for label in ("Keep Study", "I consent to one local suggestion", "Allow only Dayplan"):
            require(find(label)["checked"] == "false", "Local approval survived")
        press("Keep Study", "I consent to one local suggestion", "Allow only Dayplan", "120 min", delay=1)
        require(any("Required  Study" in n["text"] and "Leave out  Walk" in n["text"] for n in nodes),
                "Wrong required or omitted stop")
        if not accept:
            press("Stop")
            find(original)
        else:
            press("Use shorter plan")
            find("Verified local plan.")
            require(any(n["text"] == original.rsplit("\n", 1)[0] for n in nodes), "Local update mismatch")
    print("PASS Stop kept all three stops, separate approval applied verified two-stop plan")
    fixture_delivery(True)
    shell(tap("Cancel draft"))
    time.sleep(1)
    read()
    find("Save unverified. Check Calendar before trying again.")
    require(any(n["text"] == original.rsplit("\n", 1)[0] for n in nodes), "Local plan changed on return")
    fixture_review()
    press("Stop")
    print("PASS local grants did not transfer, exact shortened draft delivered, cancel preserved local plan")


def receiver_state():
    report = shell("dumpsys package " + RECEIVER + " | grep 'User 0:'")
    states = re.findall(r"\benabled=(\d+)\b", report)
    require(len(states) == 1, "Unknown receiver state")
    return states[0]


def fixture_unavailable():
    # Change only our exact, hash-checked test APK on the disposable user 0.
    # Refuse a preexisting override. Never change permission or grant settings.
    require(PKG == SENDER and shell("am get-current-user") == "0", "Expected owner of test profile")
    press("Coffee ·")
    fixture_arm(False)
    require(receiver_state() == "0", "Receiver was not in the default state")
    try:
        shell("pm disable-user --user 0 " + RECEIVER)
        require(receiver_state() == "3", "Receiver did not become unavailable")
        press(APPROVAL)
        find("Stopped. Could not verify this handoff.")
        require(not matches(APPROVAL), "Old approval still present")
    finally:
        check_target()
        shell("pm default-state --user 0 " + RECEIVER)
        require(receiver_state() == "0", "Failed to restore receiver")
    time.sleep(1)
    read()
    find("Stopped. Could not verify this handoff.")
    fixture_arm(False)
    press("Stop")
    find("Stopped. No action pending.")
    print("PASS receiver unavailable on approval, restored with fresh grants, no automatic retry")


def show_test_dialog():
    require(PKG == SENDER, "Isolated sender required")
    shell(guarded_input("am start -W -n " + RECEIVER + "/.SafetyDialog"))
    time.sleep(1)
    read(receiver=True, dialog=True)
    find("Dayplan safety test")
    find("Close test dialog")


def window_marker(window, component, frame):
    match = re.fullmatch(r"Window\{([a-f0-9]+) u0 " + re.escape(component) + r"\}", window or "")
    require(match is not None, "Window changed during dialog test")
    return "name=" + match[1] + " " + component + ",", "alpha=1, frame=" + frame + ","


def dialog_tap(sender_window, dialog_window, bounds):
    # Strictly bound to this known 1080x2400 synthetic fixture. Require the
    # exact foreground dialog and original packing window in the input stack.
    require(bounds == "[79,432][1001,558]", "Water moved outside the calibrated fixture")
    checks = []
    for window, component, frame in (
            (dialog_window, RECEIVER + "/" + RECEIVER + ".SafetyDialog", "[120,1868][960,2337]"),
            (sender_window, SENDER + "/dev.local.packlist.MainActivity", "[0,0][1080,2400]")):
        name, geometry = window_marker(window, component, frame)
        checks.append("dumpsys input | grep -F '" + name + "' | grep -Fq '" + geometry + "' || exit 1")
    return "; ".join(checks + [guarded_input("input motionevent DOWN 540 495", dialog_window)])


def water_contact(sender_window, bounds, dialog=False):
    require(bounds == "[79,432][1001,558]", "Unexpected synthetic control")
    down = (dialog_tap(sender_window, observed_window, bounds) if dialog else
            guarded_input("input motionevent DOWN 540 495", sender_window))
    up = guarded_input("input motionevent UP 540 495")
    # Reduce the emulator's current touch-target section to a single status in
    # the guest. Never return input history, coordinates or unrelated windows.
    report = (
        "dumpsys input | awk '"
        "/^ *TouchStatesByDisplay:/ {seen=1; active=1; next} "
        "active && /^  [^ ]/ {active=0} "
        "active && /targetFlags=/ && index($0, \"dev.local.dayplan.sender/dev.local.packlist.MainActivity\") "
        "{target=1; if (index($0, \"OBSCURED\")) obscured=1} "
        "END {if (seen) print (target ? (obscured ? \"obscured\" : \"sender\") : \"no-sender\")}'"
    )
    status = shell(down + "; " + report + "; " + up)
    require(status in ("sender", "obscured", "no-sender"), "Unknown Android input routing")
    if not dialog:
        require(status == "sender", "Control did not target the synthetic packing window")
    return status


def fixture_dialog():
    require(shell("wm size") == "Physical size: 1080x2400" and
            shell("wm density") == "Physical density: 420" and shell("wm user-rotation") == "lock 0",
            "Unexpected test display")
    press("Coffee ·")
    fixture_arm(False)
    show_test_dialog()
    press("Close test dialog")
    find("Stopped. No action pending.")
    fixture_review()
    press("Stop")
    print("PASS real dialog interrupted armed review and cleared grants")
    press("Undo Coffee")
    press("Open local packing")
    idle("000")
    water_contact(observed_window, find("Water")["bounds"])
    read()
    idle("100")
    press("Water")
    idle("000")
    packing = observed_window
    bounds = find("Water")["bounds"]
    show_test_dialog()
    routing = water_contact(packing, bounds, dialog=True)
    time.sleep(.6)
    read(receiver=True, dialog=True)
    find("Dayplan safety test")
    press("Close test dialog")
    require(observed_window == packing and find("Water")["bounds"] == bounds, "Packing window changed")
    idle("000")
    water_contact(packing, bounds)
    read()
    idle("100")
    print("PASS dialog contact caused no change, controls worked before and after. Android target", routing)


def packed(expected):
    state = "".join("1" if find(item)["checked"] == "true" else "0" for item in ("Water", "Map", "Torch"))
    require(state == expected, f"Packing state {state}, expected {expected}")


def idle(expected):
    packed(expected)
    for grant in ("I consent", "Allow only"):
        require(find(grant)["checked"] == "false", "Grant survived stop")
    find("Stop")


def packing():
    press("Open local packing")
    idle("000")
    press("Pack missing")
    idle("000")
    find("Stopped. Consent and the Dayplan grant")
    press("I consent", "Pack missing")
    idle("000")
    press("Allow only", "Pack missing")
    idle("000")
    print("PASS missing consent, missing app grant and reset")
    for interrupt in (tap("Stop"), tap("Water"), guarded_input("input keyevent BACK")):
        cmd = "; ".join([tap("I consent"), tap("Allow only"), tap("Pack missing"), "sleep 0.2", interrupt])
        shell(cmd)
        time.sleep(2)
        read()
        idle("000")
        find("Stopped")
        print("PASS interruption and no delayed click")
    press("Map", "I consent", "Allow only", "Pack missing", delay=4)
    idle("111")
    find("Verified. All packed.")
    print("PASS pack around a manual checkmark")
    press("I consent", "Allow only", "Review and clear", delay=1)
    packed("111")
    press("Uncheck Water", delay=1)
    packed("011")
    find("Uncheck Map")
    press("Stop")
    idle("011")
    print("PASS distinct clear approvals and Stop")


def guide():
    press("Open local packing")
    press("Map", "I consent", "Allow only", "Guide me")
    packed("010")
    find("Guide · Check Water")
    press("Water")
    find("Guide · Check Torch")
    packed("110")
    press("Torch")
    idle("111")
    find("Verified. All packed.")
    print("PASS guide skips checked items and follows manual updates")
    press("I consent", "Allow only", "Review and clear", delay=1)
    shell(guarded_input("input keyevent HOME"))
    time.sleep(1)
    shell(LAUNCHER + " -f 0x10200000")
    read()
    idle("111")
    find("Stopped")
    require(not matches("Uncheck "), "Review unexpectedly resumed")
    print("PASS background return has no pending action")


def outline():
    # Only this opt-in test checks rendering. ViewOverlay isn't in the UI tree.
    # Compare the middle half of the top stroke on the guest. Only a pass/fail
    # result crosses ADB. No image, pixel values or file leaves the pipeline.
    require(shell("wm size") == "Physical size: 1080x2400" and
            shell("wm density") == "Physical density: 420", "Unexpected display fixture")
    press("Open local packing")

    def check_rows(active):
        find("Packing list")
        find("Stop")
        for label in ("Water", "Map", "Torch"):
            left, top, right, bottom = map(int, re.findall(r"\d+", find(label)["bounds"]))
            require(0 <= left < right <= 1080 and 0 <= top < bottom <= 2400 and
                    right - left > 600 and bottom - top > 100, "Unexpected synthetic panel")
            width = (right - left) // 2
            start = left + (right - left) // 4
            # Android 16 screencap raw header followed by RGBA8888 scanlines.
            offset = 16 + 4 * (1080 * (top + 3) + start)
            rgb = "0 100 83" if active == label else "255 255 255"
            command = (
                "dumpsys window | grep mCurrentFocus | grep -Eq ' dev[.]local[.]packlist/[^ ]*MainActivity' "
                "|| exit 1; "
                f"screencap | od -An -v -w4 -t u1 -j {offset} -N {width * 4} | "
                "awk 'NF == 4 && ($1 \" \" $2 \" \" $3) == \"" + rgb + "\" && $4 == 255 {matched++} "
                "END {if (matched == " + str(width) + ") print \"pass\"}'"
            )
            require(shell(command) == "pass", f"Unexpected stroke for {label} while guiding {active}")

    check_rows(None)
    press("Map", "I consent", "Allow only", "Guide me")
    find("Guide · Check Water")
    check_rows("Water")
    press("Water")
    find("Guide · Check Torch")
    check_rows("Torch")
    press("Stop")
    idle("110")
    check_rows(None)
    print("PASS guide outline starts on Water, moves to Torch and disappears on Stop")


def timeout():
    press("Open local packing")
    press("Water", "I consent", "Allow only", "Review and clear", delay=1)
    find("Uncheck Water")
    time.sleep(62)
    read()
    idle("100")
    find("Session expired.")
    print("PASS 60 second deadline without approval")


def grant_timeout():
    press("Coffee ·")
    press("Review app options")
    press("Find coffee shops")
    press("I consent", "Allow only")
    for grant in ("I consent", "Allow only"):
        require(find(grant)["checked"] == "true", "Grant was never selected")
    time.sleep(62)
    read()
    find("Setup expired or unsafe.")
    for grant in ("I consent", "Allow only"):
        require(find(grant)["checked"] == "false", "Setup grant survived")
    press("Check app and review")
    find("Both grants are required.")
    require(not matches("Open Google"), "Expired selection authorized lookup")
    press("I consent", "Allow only", "Check app and review", delay=1)
    find("Ready for approval")
    press("Stop")
    print("PASS grants expired before lookup and fresh choices restored review")


def review_timeout():
    press("Coffee ·")
    press("Review app options")
    press("Find coffee shops")
    press("I consent", "Allow only", "Check app and review", delay=1)
    find("Ready for approval")
    require(find("Open Google Maps once")["enabled"] == "true", "Expected live review")
    time.sleep(62)
    read()
    find("Stopped. Review expired")
    require(not matches("Open Google"), "Expired approval still visible")
    press("Review app options")
    press("Find coffee shops")
    for grant in ("I consent", "Allow only"):
        require(find(grant)["checked"] == "false", "Expired grant reused")
    press("Stop")
    print("PASS expired Maps approval discarded with both grants")


def interrupt():
    press("Open local packing")
    cmd = "; ".join([tap("I consent"), tap("Allow only"), tap("Pack missing"),
                     "sleep 2", tap("Stop")])
    shell(cmd)
    time.sleep(2)
    read()
    idle("100")
    find("Stopped")
    print("PASS Stop preserves the first verified click and cancels the next")
    press("I consent", "Allow only", "Guide me")
    find("Guide · Check Map")
    press("Torch")
    idle("100")
    find("Stopped")
    print("PASS touching a different row cancels guidance without changing it")
    press("I consent", "Allow only", "Review and clear", delay=1)
    find("Uncheck Water")
    require(shell("wm user-rotation") == "lock 0", "Expected locked portrait fixture")
    try:
        shell("wm user-rotation lock 1")
        time.sleep(2)
        read()
        require(find("Stop")["enabled"] == "true", "Stop unavailable in landscape")
        require(not matches("Uncheck "), "Approval survived recreation")
        require(int(re.findall(r"\d+", find("Stop")["bounds"])[2]) > 1080, "No landscape layout")
    finally:
        shell("wm user-rotation lock 0")
        time.sleep(2)
    read()
    idle("000")
    require(not matches("Uncheck "), "Approval resumed on return to portrait")
    print("PASS rotation discards transient list and approval, Stop available in landscape")


def sleep_interrupt():
    press("Open local packing")
    cmd = "; ".join([tap("I consent"), tap("Allow only"), tap("Pack missing"),
                     "sleep 0.25", guarded_input("input keyevent KEYCODE_SLEEP")])
    try:
        shell(cmd)
        time.sleep(3)
        require("mWakefulness=Asleep" in shell("dumpsys power | grep mWakefulness="),
                "Sleep not established")
    finally:
        shell("input keyevent KEYCODE_WAKEUP")
    time.sleep(3)
    # A locked guest must be left alone. Never attempt to dismiss the keyguard.
    read()
    idle("000")
    find("Stopped")
    print("PASS sleep interrupted packing, no resumption on wake")


def back_gesture():
    require(shell("settings get secure navigation_mode") == "2", "Require gesture navigation")
    require("1080x2400" in shell("wm size"), "Expected portrait fixture")
    press("Open local packing")
    shell(guarded_input("input swipe 1 920 720 920 360"))
    time.sleep(.8)
    read()
    find("Build an outing")
    print("PASS idle Back swipe returns to the planner")
    press("Coffee ·")
    press("Review app options")
    press("Find coffee shops")
    press("I consent", "Allow only")
    # Before lookup a normal touch does not cancel. Check the screen while
    # dragging inwards from the edge, then reverse direction without committing.
    gesture_window = observed_window
    shell(guarded_input("input motionevent DOWN 1 920", gesture_window))
    try:
        shell(guarded_input("input motionevent MOVE 85 920; input motionevent MOVE 180 920"))
        read()
        find("Stopped. No action pending.")
    finally:
        shell(guarded_input("input motionevent MOVE 45 920; input motionevent MOVE 1 920; input motionevent UP 1 920",
                            gesture_window))
    time.sleep(.7)
    read()
    find("Stopped. No action pending.")
    press("Review app options")
    press("Find coffee shops")
    for label in ("I consent", "Allow only"):
        require(find(label)["checked"] == "false", "Back restored an earlier grant")
    press("Stop")
    print("PASS review stops before Back release and stays stopped after reversal")


def plan():
    for stop in ("Coffee ·", "Study ·", "Walk ·"):
        press(stop)
    press("Fit to a time")
    press("90 min")
    find("Both grants")
    press("I consent", "Allow only", "90 min", delay=1)
    require(any("Leave out  Study" in n["text"] for n in nodes), "Missing omission preview")
    press("Stop")
    require(any("Study" in n["text"] and "Walk" in n["text"] for n in nodes), "Plan changed on Stop")
    press("Fit to a time")
    press("I consent", "Allow only", "90 min", delay=1)
    press("Use shorter plan")
    find("Verified local plan.")
    require(any("Coffee" in n["text"] and "Walk" in n["text"] and "Study" not in n["text"]
                for n in nodes), "Unexpected schedule")
    print("PASS proposal grants, preview, stop, approval and schedule read-back")


def required_stops():
    for stop in ("Coffee ·", "Study ·", "Walk ·"):
        press(stop)
    original = next(n["text"] for n in nodes if "Study" in n["text"] and "Walk" in n["text"])
    press("Fit to a time")
    press("Keep Study", "I consent", "Allow only", "30 min")
    find("Required stops do not fit. Plan unchanged.")
    find(original)
    press("Fit to a time")
    for label in ("Keep Study", "I consent", "Allow only"):
        require(find(label)["checked"] == "false", "Stale option " + label)
    press("Keep Study", "I consent", "Allow only", "90 min", delay=1)
    require(any("Required  Study" in n["text"] and "Leave out  Coffee, Walk" in n["text"]
                for n in nodes), "Missing required or omitted stops")
    press("Use shorter plan")
    find("Verified local plan.")
    find("Undo Study")
    require(any(n["text"].endswith("  Study") and "–" in n["text"] and "\n" not in n["text"]
                for n in nodes), "Expected only Study in schedule")
    print("PASS required stops prevent impossible edits and survive schedule verification")


def handoff():
    for label, package in (("Samsung Calendar", "com.samsung.android.calendar"),
                           ("Google Calendar", "com.google.android.calendar"),
                           ("Find coffee shops", "com.google.android.apps.maps")):
        if not matches("Review app options"):
            press("Coffee ·")
        press("Review app options")
        press(label)
        find(package)
        if package.endswith(".maps"):
            find("Search query\ncoffee shops\n\nView  geo:0,0?q=coffee%20shops")
        else:
            draft = find("Insert  content://com.android.calendar/events")["text"]
            require(all(field in draft for field in ("Title\nCoffee", "Start  ", "End    ", "Description\n",
                                                     "If asked to sign in", "Check Calendar before retrying.")),
                    "Calendar disclosure incomplete")
        press("Check app and review")
        find("Both grants")
        press("I consent", "Allow only", "Check app and review", delay=1)
        if label != "Samsung Calendar":
            find("Ready for approval")
            find(package + "\n")
            require(find("Open Google")["enabled"] == "true", "Approval unavailable")
            press("Stop")
            find("Stopped")
            print("PASS stopped before launch", label)
        else:
            find("Stopped. App unavailable")
            print("PASS unavailable handler refused", label)


def back_if_focused(package):
    # A handler can forward to another app between two host-side observations.
    # Run the ownership check in the guest immediately before each Back input.
    result = shell("if dumpsys window | grep mCurrentFocus | grep -Fq ' " + package +
                   "/'; then input keyevent BACK && echo sent; else echo changed; fi")
    require(result == "sent", "Recipient lost focus. Back withheld and return unverified")


def roundtrip(label, package, approval, expected):
    # Explicit opt-in suite for the account-free, network-isolated test fixture only.
    press("Coffee ·")
    press("Review app options")
    press(label)
    find(package)
    press("I consent", "Allow only", "Check app and review", delay=1)
    find("Ready for approval")
    find(package + "\n")
    if package.endswith(".maps"):
        find("Search query\ncoffee shops\n\nView  geo:0,0?q=coffee%20shops")
    else:
        draft = find("Insert  content://com.android.calendar/events")["text"]
        require("Title\nCoffee\n" in draft and "Description\n" in draft, "Unexpected preview")
    check_target()
    require(not shell("ip route"), "Unexpected network route")
    shell(tap(approval))
    # Check window ownership only. Never dump the recipient UI or tap inside it.
    # An account-free Calendar may transfer focus again during startup. Test
    # immediate cancellation on first focus, never navigate a redirected screen.
    def owner():
        focus = shell("dumpsys window | grep mCurrentFocus")
        if "mCurrentFocus=null" in focus:
            return None
        match = re.search(r"\s([A-Za-z0-9_.]+)/", focus)
        require(match is not None, "Unknown foreground window")
        return match.group(1)

    deadline = time.monotonic() + 10
    while True:
        current = owner()
        if current == package:
            break
        require(current in (None, PKG), "Unexpected recipient. Do not interact")
        require(time.monotonic() < deadline, "Expected recipient did not take focus")
        time.sleep(.15)
    print("PASS target focused", package)
    if package == "com.google.android.apps.maps":
        # Initial focus may precede the end of the opening transition. Keep
        # the same input bound and check ownership again after settling.
        time.sleep(2)
    for _ in range(3):
        current = owner()
        if current == PKG:
            break
        require(current == package, "Recipient changed. Back withheld and return unverified")
        back_if_focused(package)
        time.sleep(1.5)
    require(owner() == PKG, "No Dayplan return within three guarded Back inputs. Outcome unverified")
    read()
    find(expected)
    find("Review app options")
    require(not matches("Open Google"), "Reused approval")
    press("Review app options")
    press(label)
    for grant in ("I consent", "Allow only"):
        require(find(grant)["checked"] == "false", "Grant reused on return")
    press("Stop")
    print("PASS unverified return and fresh grants", package)


def maps_return():
    roundtrip("Find coffee shops", "com.google.android.apps.maps", "Open Google Maps once",
              "Maps returned. Search results unverified.")


def calendar_return():
    roundtrip("Google Calendar", "com.google.android.calendar", "Open Google Calendar once",
              "Save unverified. Check Calendar before trying again.")


def privacy():
    press("Privacy and connections")
    press("Check on this device")
    sdk = int(shell("getprop ro.build.version.sdk"))
    report = find(f"Android API {sdk} · Microphone permission not granted.")["text"]
    require("App function calls are disabled." in report, "Missing invocation restriction")
    if sdk < 36:
        require("requires Android 16 or later" in report, "Unexpected service probe")
    else:
        require("Dayplan has no permission" in report or "did not provide the AppFunctions service" in report,
                "Unexpected AppFunctions availability")
    print("PASS", report.replace("\n", " "))
    press("Stop")
    find("Build an outing")
    print("PASS local permissions report and dismissal")


def scroll_to(label):
    for _ in range(5):
        if matches(label):
            bounds = list(map(int, re.findall(r"\d+", find(label)["bounds"])))
            if bounds[3] - bounds[1] >= 105:
                return
        shell(guarded_input("input swipe 540 900 540 570 450"))
        time.sleep(.6)
        read()
    raise RuntimeError("Could not reach " + label)


def large_text():
    # The caller sets the disposable display fixture and restores it afterward.
    require(shell("settings get system font_scale") == "1.6", "Expected 160% text fixture")
    require("1080x2400" in shell("wm size") and "Override" not in shell("wm size"),
            "Expected standard portrait resolution")
    for label in ("Open local packing", "I consent", "Allow only", "Guide me"):
        scroll_to(label)
        press(label)
    find("Guide · Check Water")
    packed("000")
    press("Water")
    find("Guide · Check Map")
    packed("100")
    press("Stop")
    find("Stopped")
    packed("100")
    for label in ("I consent", "Allow only"):
        scroll_to(label)
        require(find(label)["checked"] == "false", "Grant survived Stop")
    print("PASS large text guide, manual advance, Stop and cleared grants")


def clipped_plan():
    require("1080x1100" in shell("wm size"), "Expected short 1080x1100 fixture")
    for label in ("Coffee ·", "Study ·", "Walk ·", "Fit to a time", "I consent", "Allow only", "90 min"):
        scroll_to(label)
        press(label)
    find("Use shorter plan")
    press("Use shorter plan")
    find("Update unverified. Check your plan.")
    shell(guarded_input("input swipe 540 900 540 690 450"))
    time.sleep(.6)
    read()
    require(any("Coffee" in n["text"] and "Walk" in n["text"] and "Study" not in n["text"]
                for n in nodes), "Shorter plan missing after scroll")
    find("Update unverified.")
    print("PASS clipped local update stays unverified after scrolling")


def clipped():
    # Fixture is a compact portrait viewport. No device settings are changed here.
    require("1080x1300" in shell("wm size"), "Expected compact 1080x1300 portrait fixture")
    for label in ("Coffee ·", "Review app options", "Google Calendar"):
        scroll_to(label)
        press(label)
    scroll_to("Check app and review")
    press("I consent", "Allow only", "Check app and review", delay=1.3)
    if matches("Open Google"):
        enabled = find("Open Google")["enabled"]
        press("Stop")
        raise RuntimeError(f"Incomplete preview retained approval control (enabled={enabled})")
    find("Stopped. Full preview")
    find("Build an outing")
    print("PASS clipped recipient or data prevents handoff")


def voice():
    press("Suggest stops by voice")
    press("Check support")
    find("Check microphone access")
    # Use the OS dialog's deny control. Never grant audio access or call pm grant.
    press("I consent", "Allow Dayplan")
    shell(tap("Request microphone permission"))
    time.sleep(1)
    focus = shell("dumpsys window | grep mCurrentFocus")
    controller = focused_window(focus, ("com.android.permissioncontroller", "com.google.android.permissioncontroller"))
    xml = run("exec-out", "uiautomator", "dump", "/dev/tty")
    root = ET.fromstring(xml[xml.index("<hierarchy"):xml.index("</hierarchy>")+12])
    deny = [node for node in root.iter("node")
            if node.get("package") in ("com.android.permissioncontroller", "com.google.android.permissioncontroller")
            and node.get("resource-id", "").endswith((":id/permission_deny_button",
                                                     ":id/permission_deny_and_dont_ask_again_button"))]
    require(len(deny) == 1, "Missing unambiguous OS denial control")
    require(deny[0].get("enabled") == "true" and deny[0].get("clickable") == "true",
            "OS denial control unavailable")
    require(shell("dumpsys window | grep mCurrentFocus") == focus, "Permission dialog changed")
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", deny[0].get("bounds")))
    shell(guarded_input(f"input tap {(x1+x2)//2} {(y1+y2)//2}", controller))
    time.sleep(.8)
    check_target()
    read()
    find("Microphone permission not granted")
    for grant in ("I consent", "Allow Dayplan"):
        require(find(grant)["checked"] == "false", "Pre-dialog voice grant survived")
    print("PASS Android microphone permission denied")
    press("I consent", "Allow Dayplan", "Check support")
    find("Check microphone access")
    for grant in ("I consent", "Allow Dayplan"):
        require(find(grant)["checked"] == "false", "Voice grant not revoked")
    press("Back to plan")
    find("Build an outing")
    require(not matches("Review app options"), "Unexpected voice proposal")
    print("PASS no microphone grant, no voice proposal")


def check_trip_summary(origin, current, visible):
    # Independent of the app's result message. Require the same foreground
    # window, exactly these visible labels and two read-only values in order.
    require(origin and origin == current, "Unexpected summary window")
    labels = [node["text"] for node in visible]
    fields = ["Day pass · Ready", "Travel bag · Still needed"]
    expected = ["Agent Preview", "Stop", "Verified · Trip summary matches",
                "Trip summary", *fields, "Back to checklist"]
    require(sorted(labels) == sorted(expected), "Unexpected summary contents")
    require([name for name in labels if name in fields] == fields, "Wrong field order")
    for node in visible:
        interactive = node["text"] in ("Stop", "Back to checklist")
        require(node.get("enabled") == "true" and node.get("checkable") == "false" and
                node.get("clickable") == ("true" if interactive else "false"), "Unexpected summary control")


PREVIEW_CONSENT = "I consent to one local review"
PREVIEW_ALLOW = "Allow only Dayplan (dev.local.packlist)"


def check_preview_checklist(visible, opening, *, reviewing=False):
    # Require the same exact controls before setup and while armed. In
    # particular, a "Stopped" status must never satisfy a search for Stop.
    review = "Review trip summary" if opening else "Review one click"
    approval = "Approve · Open trip summary" if opening else "Approve · Check Day pass"
    disclosure = ("Open Trip summary in Dayplan. It will show Day pass as ready and Travel bag as still needed. "
                  "No rows change and nothing is sent." if opening else
                  "Sample trip · Read both rows and check Day pass once. Travel bag must stay empty. "
                  "Nothing leaves this app.")
    grants = (PREVIEW_CONSENT, PREVIEW_ALLOW)
    boxes = ("Day pass", "Travel bag", *grants)
    expected = ["Agent Preview", "Stop", disclosure, *boxes, review]
    if reviewing:
        message = "Open local summary · 60 seconds" if opening else "Check Day pass once · 60 seconds"
        expected.extend([message, approval])
    else:
        allowed = {"Stopped · No action pending", "Stopped · No action approved",
                   "Setup expired or unsafe. Choose both grants again.",
                   "Verified · Only Day pass changed" if opening else "Ready · Both rows must start empty"}
        status = [n["text"] for n in visible if n["text"] in allowed]
        require(len(status) == 1, "Missing or conflicting preview status")
        expected.extend(status)
    require(sorted(n["text"] for n in visible) == sorted(expected), "Unexpected preview checklist contents")
    for node in visible:
        label = node["text"]
        require(node.get("enabled") == ("false" if reviewing and label in (*grants, review) else "true") and
                node.get("checkable") == ("true" if label in boxes else "false") and
                node.get("checked") == ("true" if opening and label == "Day pass" else "false") and
                node.get("clickable") == ("true" if label in (*boxes, review, approval, "Stop") else "false"),
                "Unexpected preview checklist control")


FIXTURE_HOME = "com.google.android.apps.nexuslauncher"


def require_home_activity(window):
    require(" u0 " + FIXTURE_HOME + "/" in window and
            window.split("/", 1)[1] in (".NexusLauncherActivity}", FIXTURE_HOME + ".NexusLauncherActivity}"),
            "Unexpected launcher activity or user")


def require_agent_start():
    # A completed boot may still have an error dialog in front. Check
    # metadata only, before either starting the runner or replacing a task.
    require(shell("getprop ro.build.version.sdk") in ("34", "36") and
            shell("getprop sys.boot_completed") == "1", "Unexpected or unready preview image")
    window = focused_window(shell("dumpsys window | grep mCurrentFocus"), (FIXTURE_HOME, PKG))
    if (" " + FIXTURE_HOME + "/") in window:
        require_home_activity(window)
    else:
        require_preview_window(window, launcher=window.endswith(".agent.PreviewLauncher}"))


def require_fixture_home():
    # Check only the stock fixture's focus metadata. No tree or input on Home.
    focus = shell("dumpsys window | grep mCurrentFocus")
    require_home_activity(focused_window(focus, (FIXTURE_HOME,)))


def background_preview():
    require_preview_window(observed_window)
    shell(guarded_input("input keyevent HOME"))
    time.sleep(1)
    require_fixture_home()
    check_target()


def resume_preview_after_home():
    origin = observed_window
    background_preview()
    shell(LAUNCHER + " -f 0x10200000")
    read(expected_window=origin)
    require(origin == observed_window, "Preview window changed on return")


def preview_identity(window):
    require_preview_window(window)
    require(focused_window(shell("dumpsys window | grep mCurrentFocus"), (PKG,)) == window,
            "Lost preview focus before restart check")
    pid = shell("pidof " + PKG)
    require(re.fullmatch(r"[1-9][0-9]*", pid), "Expected one preview process")
    return pid, window


def restart_preview():
    # launch() checks the target and force-stops only this preview package.
    # No data clearing or instrumentation is needed to simulate a cold start.
    old_pid, old_window = preview_identity(observed_window)
    launch()
    new_pid, new_window = preview_identity(observed_window)
    require(old_pid != new_pid and old_window != new_window, "Cold restart unconfirmed")


def preview_task():
    report = shell("dumpsys window | grep 'mFocusedApp=.*dev.local.packlist/'")
    match = re.fullmatch(r"mFocusedApp=ActivityRecord\{([0-9a-fA-F]+) u0 dev\.local\.packlist/"
                         r"(?:dev\.local\.packlist)?\.agent\.AgentPreviewActivity t([0-9]+)\}", report)
    require(match, "Expected one focused preview activity record")
    return match.groups()


def recreate_preview():
    # Only the disposable preview. Keep the task, activity record and app data.
    require(agent and args.suite in ("agent-trip-recreate", "agent-summary-recreate") and PKG == "dev.local.packlist",
            "Unexpected recreation fixture")
    old_pid, old_window = preview_identity(observed_window)
    record = preview_task()
    background_preview()
    require_fixture_home()
    shell("am kill --user 0 dev.local.packlist")
    time.sleep(2)
    check_target()
    require_fixture_home()
    shell(LAUNCHER + " -f 0x10200000")
    current = focused_window(shell("dumpsys window | grep mCurrentFocus"), (PKG,))
    new_pid, new_window = preview_identity(current)
    require(old_pid != new_pid and old_window != new_window and preview_task() == record,
            "Original task recreation unconfirmed")
    read(expected_window=new_window)


def agent_ui():
    def idle(checked=False):
        check_preview_checklist(nodes, opening=checked)

    def arm():
        press(PREVIEW_CONSENT, PREVIEW_ALLOW, "Review one click", delay=1.1)
        check_preview_checklist(nodes, opening=False, reviewing=True)

    def check_fresh_start():
        idle()
        require(not matches("Verified") and not matches("Review trip summary"), "Stale verification")
        find("Ready · Both rows must start empty")
        press("Review one click", delay=1.1)
        idle()
        find("Stopped")

    idle()
    if args.suite == "agent-timeout":
        arm()
        time.sleep(62)
        read()
        idle()
        find("Stopped")
        print("PASS Agent Preview deadline cleared both grants with zero changes")
        return

    def interrupt_review(action, checked):
        if action == "Back":
            shell(guarded_input("input keyevent BACK"))
            time.sleep(.6)
            read()
        else:
            press(action)
        idle(checked)
        find("Stopped")

    if args.suite == "agent-ui":
        press("Review one click")
        idle()
        find("Stopped")
        for action in ("Stop", "Travel bag", "Back"):
            arm()
            interrupt_review(action, False)
    if args.suite == "agent-trip-restart":
        arm()
        restart_preview()
        check_fresh_start()
    arm()
    press("Approve · Check Day pass")
    idle(checked=True)
    find("Verified · Only Day pass changed")
    if args.suite == "agent-ui":
        print("PASS Agent Preview missing consent, Stop, override, Back, one click and read-back")
        return

    def review_trip():
        find("Open Trip summary in Dayplan.")
        press(PREVIEW_CONSENT, PREVIEW_ALLOW, "Review trip summary", delay=1.1)
        check_preview_checklist(nodes, opening=True, reviewing=True)

    press("Review trip summary")
    idle(checked=True)
    find("Stopped")
    if args.suite == "agent-trip-grant-interrupt":
        for interrupt in ("Stop", "Home"):
            press(PREVIEW_CONSENT, PREVIEW_ALLOW)
            require(all(find(label)["checked"] == "true" for label in (PREVIEW_CONSENT, PREVIEW_ALLOW)),
                    "Expected two live setup grants")
            require(not matches("Approve ·") and not matches("Trip summary"), "Early dispatch or approval")
            if interrupt == "Home":
                resume_preview_after_home()
            else:
                press("Stop")
            idle(checked=True)
            find("Stopped")
            press("Review trip summary", delay=1.1)
            idle(checked=True)
            find("Stopped")
        review_trip()
        interrupt_review("Stop", True)
        print("PASS Stop and Home cleared both setup grants, fresh review stopped without navigation")
        return
    if args.suite == "agent-trip-grant-timeout":
        # The verified pass can survive setup expiry. The first grant cannot.
        origin = observed_window
        press(PREVIEW_CONSENT)
        require(find(PREVIEW_CONSENT)["checked"] == "true" and find(PREVIEW_ALLOW)["checked"] == "false",
                "Expected consent alone")
        require(not matches("Approve ·") and not matches("Trip summary"), "Early navigation review")
        time.sleep(62)
        read()
        require(observed_window == origin, "Window changed during setup")
        idle(checked=True)
        find("Setup expired or unsafe. Choose both grants again.")
        press(PREVIEW_ALLOW)
        require(find(PREVIEW_ALLOW)["checked"] == "true" and find(PREVIEW_CONSENT)["checked"] == "false",
                "Expected app grant alone")
        press("Review trip summary", delay=1.1)
        idle(checked=True)
        find("Stopped")
        review_trip()
        interrupt_review("Stop", True)
        print("PASS partial consent expired, late app grant refused, fresh review stopped without navigation")
        return
    review_trip()
    if args.suite == "agent-trip-recreate":
        recreate_preview()
        check_fresh_start()
        print("PASS original task recreated with new process, empty checklist and no review authority")
        return
    if args.suite == "agent-trip-restart":
        restart_preview()
        check_fresh_start()
        print("PASS both armed reviews lost grants, approval and checklist state across cold restarts")
        return
    if args.suite == "agent-trip-timeout":
        time.sleep(62)
        read()
        idle(checked=True)
        find("Stopped")
        print("PASS navigation deadline preserved the verified checklist without opening the summary")
        return
    if args.suite == "agent-trip-interrupt":
        require(shell("wm user-rotation") == "lock 0", "Expected locked portrait fixture")
        resume_preview_after_home()
        idle(checked=True)
        find("Stopped")
        review_trip()
        try:
            shell(guarded_input("wm user-rotation lock 1"))
            time.sleep(2)
            read()
            stop = find("Stop")
            require(stop["enabled"] == "true" and int(re.findall(r"\d+", stop["bounds"])[2]) > 1080,
                    "Stop not available in landscape")
            require(not matches("Approve ·") and not matches("Trip summary"), "Navigation survived rotation")
        finally:
            check_target()
            shell("wm user-rotation lock 0")
            time.sleep(2)
        read()
        idle()
        require(not matches("Review trip summary"), "Old verification survived recreation")
        print("PASS navigation canceled on Home, rotation cleared proof and grants, portrait restored")
        return
    if args.suite == "agent-trip":
        for action in ("Stop", "Travel bag", "Back"):
            interrupt_review(action, True)
            review_trip()
    else:
        require(args.suite == "agent-summary-recreate", "Unexpected navigation suite")
    origin = observed_window
    press("Approve · Open trip summary")
    check_trip_summary(origin, observed_window, nodes)
    if args.suite == "agent-summary-recreate":
        # The same activity must not restore the previous result UI or
        # treat a verified destination as permission for a new review.
        recreate_preview()
        check_fresh_start()
        print("PASS restored task dropped the verified summary, both rows and all review authority")
        return
    press("Back to checklist")
    idle(checked=True)
    press(PREVIEW_CONSENT, PREVIEW_ALLOW, "Day pass")
    idle()
    print("PASS separate approval, cancellation, two summary fields, manual return and edit revocation")


ASSISTANT_CONSENT = "I consent to one local draft"
ASSISTANT_GRANT = "Allow only dev.local.assistant"
ASSISTANT_REVIEW = "Review local draft"
ASSISTANT_APPROVE = "Approve once · Create local draft"
ASSISTANT_DISCLOSURE = "Local draft in dev.local.assistant · 60 seconds · Nothing sent or scheduled"
ASSISTANT_VERIFIED = "Verified local draft · Nothing sent or scheduled"
ASSISTANT_STOPPED = "Stopped · Choose both grants again"
ASSISTANT_EXPIRED = "Setup expired or unsafe. Choose both grants again."
ASSISTANT_READY = "Synthetic data · Local draft only"
CUSTOM_READY = "Local draft · Clears 5 min after first input"
OFFERS = "Laptop A · 1520 g · USD 750\nLaptop B · 1200 g · USD 900\nChoose the "
QUESTION = "Can you review the outline?\nToday · 2027-05-14 · follow up tomorrow at 9:00 UTC"
FOLLOW_UP = "\nFollow up · 15 May 2027 09:00 UTC"
ASSISTANT_CASES = (
    ("Plan a workshop", "Create event draft",
     "Design workshop · Example Hall\n14 May 2027 10:00 · 60 min · America/New_York",
     "Design workshop · Example Hall\n14 May 2027 10:00 – 14 May 2027 11:00\nAmerica/New_York"),
    ("Compare by weight", "Create one-item list", OFFERS + "lighter laptop",
     "1 item · Laptop B · 1200 g · USD 900"),
    ("Reply yes", "Draft reply and reminder", QUESTION, "Yes, I can review the outline." + FOLLOW_UP),
    ("Plan a lab visit", "Create event draft",
     "Robotics lab · Sample Center\n14 May 2027 10:00 · 90 min · America/New_York",
     "Robotics lab · Sample Center\n14 May 2027 10:00 – 14 May 2027 11:30\nAmerica/New_York"),
    ("Compare by price", "Create one-item list", OFFERS + "less expensive laptop",
     "1 item · Laptop A · 1520 g · USD 750"),
    ("Ask for more time", "Draft reply and reminder", QUESTION,
     "I need more time to review the outline." + FOLLOW_UP),
)


def check_assistant(case, message):
    expected = ["Task review", "Stop", message]
    buttons = {"Stop"}
    boxes = set()
    if message == ASSISTANT_DISCLOSURE:
        expected.append(ASSISTANT_APPROVE)
        buttons.add(ASSISTANT_APPROVE)
    expected.extend(case[1:])
    if message in (ASSISTANT_READY, ASSISTANT_STOPPED, ASSISTANT_EXPIRED, CUSTOM_READY):
        expected.extend((ASSISTANT_CONSENT, ASSISTANT_GRANT, ASSISTANT_REVIEW))
        boxes.update((ASSISTANT_CONSENT, ASSISTANT_GRANT))
        buttons.add(ASSISTANT_REVIEW)
    require([n["text"] for n in nodes] == expected, "Unexpected assistant disclosures, controls or values")
    for n in nodes:
        label = n["text"]
        require(n["enabled"] == "true" and n["checked"] == "false" and
                n["checkable"] == ("true" if label in boxes else "false") and
                n["clickable"] == ("true" if label in buttons | boxes else "false"),
                "Unexpected assistant control state")


def check_keypad(values, field, message="Whole grams and USD · 5 min total", *, block=False):
    labels = ["Task review", "Stop", message, values, field]
    keys = list("123456789") + ["Erase", "0", "Next"]
    keys += ["Focus time", "Break"] if block else ["Lighter", "Cheaper"]
    require([n["text"] for n in nodes] == labels + keys, "Unexpected assistant input or retained draft")
    for n in nodes:
        require(n["enabled"] == "true" and n["checkable"] == "false" and
                n["clickable"] == ("true" if n["text"] in keys + ["Stop"] else "false"),
                "Unexpected keypad state")


def assistant_compare():
    press("Compare my two laptops")
    window = observed_window
    def enter(*actions):
        press(*actions, delay=1)
        require(observed_window == window, "Comparison window changed")

    empty = "A · — g · USD —\nB · — g · USD —"
    first = "Laptop A weight (g)"
    check_keypad(empty, first)
    enter("0")
    check_keypad(empty.replace("—", "Invalid", 1), first, "Invalid value · Use Erase")
    enter("Lighter")
    check_keypad(empty.replace("—", "Invalid", 1), first, "Check all four values and avoid a tie")
    enter("Stop")
    check_keypad(empty, first)
    started = time.monotonic()
    enter("9", "5", "0", "Next")
    check_keypad("A · 950 g · USD —\nB · — g · USD —", "Laptop A price (USD)")
    enter("7", "0", "0", "Next")
    check_keypad("A · 950 g · USD 700\nB · — g · USD —", "Laptop B weight (g)")
    enter("9", "5", "0", "Next")
    check_keypad("A · 950 g · USD 700\nB · 950 g · USD —", "Laptop B price (USD)")
    enter("6", "0", "0", "Lighter")
    check_keypad("A · 950 g · USD 700\nB · 950 g · USD 600", "Laptop B price (USD)",
                 "Check all four values and avoid a tie")
    enter("Cheaper")
    case = ("custom", "Create one-item list",
            "Laptop A · 950 g · USD 700\nLaptop B · 950 g · USD 600\nChoose the less expensive laptop",
            "1 item · Laptop B · 950 g · USD 600")
    check_assistant(case, CUSTOM_READY)
    enter(ASSISTANT_CONSENT, ASSISTANT_GRANT, ASSISTANT_REVIEW)
    check_assistant(case, ASSISTANT_DISCLOSURE)
    enter(ASSISTANT_APPROVE)
    check_assistant(case, ASSISTANT_VERIFIED)
    if args.suite == "assistant-retention":
        # Count from the first keypad batch. Restarting the timer on
        # approval or removing it during verification must fail this check.
        remaining = 310 - (time.monotonic() - started)
        require(0 < remaining < 300, "Inconclusive retention test timing")
        time.sleep(remaining)
        read(expected_window=window)
        check_keypad(empty, first)
        print("PASS comparison cleared without input after verified draft")
        return
    enter("Stop")
    check_keypad(empty, first)
    print("PASS numeric input, refusal of invalid and tied weights, exact cheaper draft and Stop")


def assistant_block():
    press("Plan a time block")
    window = observed_window
    prompt = "Time block · UTC · 5 min total"
    date = "Date (YYYYMMDD)"
    start = "UTC start (HHMM)"
    duration = "Minutes (1–480)"

    def step(*actions):
        press(*actions, delay=1)
        require(observed_window == window, "Time block window changed")

    def keypad(day="—", clock="—", minutes="—", field=date, status=prompt):
        check_keypad(f"Date · {day}\nUTC · {clock} · {minutes} min", field, status, block=True)

    keypad()
    if args.suite == "assistant-block-interrupt":
        case = ("block", "Create event draft", "Break\n01 Jan 2028 00:00 · 15 min · UTC",
                "Break\n01 Jan 2028 00:00 – 01 Jan 2028 00:15\nUTC")

        def arm():
            step(*"20280101", "Next")
            keypad("20280101", field=start)
            step(*"0000", "Next")
            keypad("20280101", "0000", field=duration)
            step("1", "5", "Break")
            check_assistant(case, CUSTOM_READY)
            step(ASSISTANT_CONSENT, ASSISTANT_GRANT, ASSISTANT_REVIEW)
            check_assistant(case, ASSISTANT_DISCLOSURE)

        arm()
        resume_preview_after_home()
        keypad()
        arm()
        step(ASSISTANT_APPROVE)
        check_assistant(case, ASSISTANT_VERIFIED)
        resume_preview_after_home()
        keypad()
        print("PASS Home cleared pending and verified Break drafts, fresh midnight review verified")
        return
    step(*"20270229", "Next")
    keypad("20270229", status="Enter a valid value first")
    step("Focus time")
    keypad("20270229", status="Check date, UTC start and minutes")
    step("Stop")
    keypad()
    step(*"20280229", "Next")
    keypad("20280229", field=start)
    step(*"2345", "Next")
    keypad("20280229", "2345", field=duration)
    step("3", "0", "Focus time")
    case = ("block", "Create event draft", "Focus time\n29 Feb 2028 23:45 · 30 min · UTC",
            "Focus time\n29 Feb 2028 23:45 – 01 Mar 2028 00:15\nUTC")
    check_assistant(case, CUSTOM_READY)
    step(ASSISTANT_CONSENT, ASSISTANT_GRANT, ASSISTANT_REVIEW)
    check_assistant(case, ASSISTANT_DISCLOSURE)
    step(ASSISTANT_APPROVE)
    check_assistant(case, ASSISTANT_VERIFIED)
    step("Stop")
    keypad()
    print("PASS invalid date refused, leap day and UTC rollover verified, Stop cleared time block")


def assistant_ui():
    if args.suite in ("assistant-block", "assistant-block-interrupt"):
        return assistant_block()
    if args.suite in ("assistant-compare", "assistant-retention"):
        return assistant_compare()
    for i, case in enumerate(ASSISTANT_CASES):
        press(case[0])
        window = observed_window
        def step(message, *actions):
            press(*actions, delay=1.1)
            require(observed_window == window, "Assistant window changed")
            check_assistant(case, message)

        check_assistant(case, ASSISTANT_READY)
        grant = (ASSISTANT_CONSENT, ASSISTANT_GRANT, ASSISTANT_REVIEW)
        if args.suite == "assistant-grant-timeout":
            press(ASSISTANT_CONSENT)
            require(observed_window == window and find(ASSISTANT_CONSENT)["checked"] == "true" and
                    find(ASSISTANT_GRANT)["checked"] == "false", "Missing partial consent")
            time.sleep(62)
            read(expected_window=window)
            check_assistant(case, ASSISTANT_EXPIRED)
            step(ASSISTANT_STOPPED, ASSISTANT_GRANT, ASSISTANT_REVIEW)
            step(ASSISTANT_DISCLOSURE, *grant)
            step(ASSISTANT_STOPPED, "Stop")
            print("PASS assistant partial consent expired, app grant alone refused, fresh review canceled")
            return
        if args.suite == "assistant-interrupt":
            step(ASSISTANT_DISCLOSURE, *grant)
            shell(guarded_input("input keyevent BACK"))
            time.sleep(.9)
            read(expected_window=window)
            check_assistant(case, ASSISTANT_STOPPED)
            step(ASSISTANT_STOPPED, ASSISTANT_REVIEW)
            step(ASSISTANT_DISCLOSURE, *grant)
            resume_preview_after_home()
            check_assistant(case, ASSISTANT_STOPPED)
            step(ASSISTANT_STOPPED, ASSISTANT_REVIEW)
            print("PASS assistant Back and Home revoked approval and both grants")
            return
        if args.suite == "assistant-timeout":
            step(ASSISTANT_DISCLOSURE, *grant)
            time.sleep(62)
            read(expected_window=window)
            check_assistant(case, ASSISTANT_STOPPED)
            step(ASSISTANT_STOPPED, ASSISTANT_REVIEW)
            print("PASS assistant approval expired and grants cleared")
            return
        if i == 0:
            step(ASSISTANT_STOPPED, ASSISTANT_REVIEW)
            step(ASSISTANT_STOPPED, ASSISTANT_CONSENT, ASSISTANT_REVIEW)
            step(ASSISTANT_DISCLOSURE, *grant)
            step(ASSISTANT_STOPPED, "Stop")
            step(ASSISTANT_STOPPED, ASSISTANT_REVIEW)
        step(ASSISTANT_DISCLOSURE, *grant)
        step(ASSISTANT_VERIFIED, ASSISTANT_APPROVE)
        step(ASSISTANT_STOPPED, "Stop")
        print("PASS assistant local draft", i + 1, flush=True)
        shell(guarded_input("input keyevent BACK"))
        time.sleep(.8)
        read(preview_launcher=True)


if __name__ == "__main__":
    if lock_review or args.suite in ("safety", "contracts", "voice-results", "split", "budget",
                                    "agent", "agent-compact", "agent-summary", "agent-split", "agent-labels"):
        instrumentation()
        raise SystemExit(0)
    launch()
    if assistant:
        assistant_ui()
        raise SystemExit(0)
    if agent:
        agent_ui()
        raise SystemExit(0)
    {"packing": packing, "guide": guide, "timeout": timeout, "plan": plan,
     "handoff": handoff, "voice": voice, "privacy": privacy, "clipped": clipped,
     "maps-return": maps_return, "calendar-return": calendar_return,
     "review-timeout": review_timeout, "interrupt": interrupt, "sleep": sleep_interrupt,
     "required": required_stops, "clipped-plan": clipped_plan, "back-gesture": back_gesture,
     "outline": outline, "large-text": large_text, "stale-window": stale_window,
     "fixture": fixture, "fixture-interrupt": fixture_interrupt,
     "fixture-unavailable": fixture_unavailable, "fixture-plan": fixture_plan,
     "fixture-dialog": fixture_dialog, "grant-timeout": grant_timeout}[args.suite]()

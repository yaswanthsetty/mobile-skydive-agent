"""Host-only safety tests. No ADB, device, SDK or third-party modules required."""
import hashlib
import os
import runpy
import sys
import unittest
from pathlib import Path
from unittest.mock import patch


class WindowChecks(unittest.TestCase):
    def setUp(self):
        source = Path(__file__).with_name("emulator-check.py")
        args = [str(source), "--serial", "emulator-5554", "--profile", ".", "packing"]
        with patch.object(sys, "argv", args), patch.dict(os.environ, ANDROID_HOME="."):
            self.api = runpy.run_path(str(source))
        self.window = "Window{ab123 u0 dev.local.packlist/.PlannerActivity}"
        self.focus = "mCurrentFocus=" + self.window

    def test_assistant_window_is_private_review_for_user_zero(self):
        verify = self.api["require_preview_window"]
        with patch.dict(verify.__globals__, assistant=True, PKG="dev.local.assistant"):
            window = "Window{123 u0 dev.local.assistant/.ReviewActivity}"
            verify(window)
            for bad in ("u1 dev.local.assistant/.ReviewActivity", "u0 dev.local.assistant/.AssistantActivity",
                        "u0 dev.local.packlist/.ReviewActivity"):
                with self.assertRaises(RuntimeError):
                    verify("Window{123 " + bad + "}")

    def test_retention_driver_does_not_press_stop_after_verification(self):
        scenario = self.api["assistant_compare"]
        presses, reads, sleeps = [], [], []
        with patch.object(self.api["args"], "suite", "assistant-retention"), patch.dict(
                scenario.__globals__, observed_window="original",
                press=lambda *items, **kwargs: presses.append(items),
                check_assistant=lambda *args: None, check_keypad=lambda *args: None,
                read=lambda **kwargs: reads.append(kwargs)), patch.object(
                self.api["time"], "monotonic", side_effect=[100, 140]), patch.object(
                self.api["time"], "sleep", side_effect=sleeps.append), patch("builtins.print"):
            scenario()
        self.assertEqual(presses[-1], (self.api["ASSISTANT_APPROVE"],))
        self.assertEqual(sleeps, [270])
        self.assertEqual(reads, [{"expected_window": "original"}])

    def test_block_interrupt_requires_reentry_and_two_fresh_grants(self):
        scenario = self.api["assistant_block"]
        events = []
        with patch.object(self.api["args"], "suite", "assistant-block-interrupt"), patch.dict(
                scenario.__globals__, observed_window="original",
                press=lambda *items, **kwargs: events.append(items),
                check_assistant=lambda case, status: events.append(status),
                check_keypad=lambda values, *args, **kwargs: events.append(values),
                resume_preview_after_home=lambda: events.append("HOME")), patch("builtins.print"):
            scenario()
        empty = "Date · —\nUTC · — · — min"
        grants = tuple(self.api["ASSISTANT_" + name] for name in ("CONSENT", "GRANT", "REVIEW"))
        self.assertEqual(events.count(grants), 2)
        self.assertEqual(events.count((self.api["ASSISTANT_APPROVE"],)), 1)
        first = events.index("HOME")
        self.assertEqual(events[first-1:first+3], [self.api["ASSISTANT_DISCLOSURE"], "HOME", empty,
                                                (*"20280101", "Next")])
        self.assertEqual(events[-3:], [self.api["ASSISTANT_VERIFIED"], "HOME", empty])

    def test_assistant_entry_rejects_retained_input_or_extra_approval(self):
        verify = self.api["check_keypad"]
        expected = ["Task review", "Stop", "Whole grams and USD · 5 min total", "empty", "field"]
        keys = list("123456789") + ["Erase", "0", "Next", "Lighter", "Cheaper"]
        nodes = [dict(text=s, enabled="true", checkable="false",
                      clickable="true" if s in keys + ["Stop"] else "false") for s in expected + keys]
        with patch.dict(verify.__globals__, nodes=nodes):
            verify("empty", "field")
            with patch.dict(nodes[3], text="previous input"), self.assertRaises(RuntimeError):
                verify("empty", "field")
            nodes.append(dict(text=self.api["ASSISTANT_APPROVE"]))
            with self.assertRaises(RuntimeError):
                verify("empty", "field")

    def test_time_block_rejects_changed_values_and_comparison_keys(self):
        verify = self.api["check_keypad"]
        prompt = "Time block · UTC · 5 min total"
        expected = ["Task review", "Stop", prompt, "UTC · 0000", "Minutes (1–480)"]
        keys = list("123456789") + ["Erase", "0", "Next", "Focus time", "Break"]
        nodes = [dict(text=s, enabled="true", checkable="false",
                      clickable="true" if s in keys + ["Stop"] else "false") for s in expected + keys]
        with patch.dict(verify.__globals__, nodes=nodes):
            def check():
                verify(expected[3], expected[4], prompt, block=True)
            check()
            for index, bad in ((-1, "Cheaper"), (3, "UTC · 0001"), (4, "Hours")):
                with patch.dict(nodes[index], text=bad), self.assertRaises(RuntimeError):
                    check()

    def test_assistant_expired_setup_requires_empty_grants(self):
        verify = self.api["check_assistant"]
        case = self.api["ASSISTANT_CASES"][0]
        message = self.api["ASSISTANT_EXPIRED"]
        labels = ["Task review", "Stop", message, *case[1:], self.api["ASSISTANT_CONSENT"],
                  self.api["ASSISTANT_GRANT"], self.api["ASSISTANT_REVIEW"]]
        nodes = [dict(text=s, enabled="true", checked="false",
                      clickable="true" if s == "Stop" or s in labels[-3:] else "false",
                      checkable="true" if s in labels[-3:-1] else "false") for s in labels]
        with patch.dict(verify.__globals__, nodes=nodes):
            verify(case, message)
            for index in (-3, -2):
                with patch.dict(nodes[index], checked="true"), self.assertRaises(RuntimeError):
                    verify(case, message)

    def test_assistant_status_alone_cannot_verify_a_draft(self):
        verify = self.api["check_assistant"]
        case = self.api["ASSISTANT_CASES"][1]
        message = self.api["ASSISTANT_VERIFIED"]
        nodes = [dict(text=s, enabled="true", clickable="true" if s == "Stop" else "false",
                      checkable="false", checked="false") for s in ["Task review", "Stop", message, *case[1:]]]
        with patch.dict(verify.__globals__, nodes=nodes):
            verify(case, message)
            for key, bad in (("text", "Laptop A"), ("clickable", "true"), ("checked", "true")):
                with patch.dict(nodes[-1], {key: bad}), self.assertRaises(RuntimeError):
                    verify(case, message)
            nodes.append(nodes[1])
            with self.assertRaises(RuntimeError):
                verify(case, message)

    def test_installed_test_runner_matches_one_signed_file(self):
        verify = self.api["check_apk"]
        app = "dev.local.packlist.test"
        path = "/data/app/~~abc/runner-123/base.apk"
        digest = hashlib.sha256(b"synthetic").hexdigest() + "  " + path
        good = {"pm path " + app: "package:" + path, "sha256sum " + path: digest,
                "dumpsys package " + app + " | grep pkgFlags=": "pkgFlags=[ TEST_ONLY ]"}
        with patch.object(Path, "is_file", return_value=True), patch.object(Path, "read_bytes", return_value=b"synthetic"):
            with patch.dict(verify.__globals__, shell=good.__getitem__):
                verify(app, "safety-tests.apk", test_only=True)
            for key, value in good.items():
                bad = ["", value + "\n" + value] if "pkgFlags" not in key else ["", "NOT_TEST_ONLY"]
                if key.startswith("pm"):
                    bad += ["package:/data/app/../base.apk", "package:" + path + " extra"]
                if key.startswith("sha"):
                    bad += ["0" * 64 + "  " + path, value + ".other"]
                for wrong in bad:
                    with patch.dict(verify.__globals__, shell={**good, key: wrong}.__getitem__):
                        with self.assertRaises(RuntimeError):
                            verify(app, "safety-tests.apk", test_only=True)

    def test_instrumentation_requires_one_unambiguous_completion(self):
        verify = self.api["check_completion"]
        expected = "PASS 7 preview accessibility checks"
        passed = "INSTRUMENTATION_RESULT: summary=" + expected
        ok = "INSTRUMENTATION_CODE: -1"
        verify([passed, ok], expected)
        for invalid in ([], [passed], [ok], [ok, passed], [passed, passed, ok], [passed, ok, ok],
                        [passed + " extra", ok], ["INSTRUMENTATION_RESULT: summary=FAIL", passed, ok],
                        [passed, ok, "INSTRUMENTATION_CODE: 0"], ["INSTRUMENTATION_FAILED: error", passed, ok],
                        [passed, "INSTRUMENTATION_ABORTED: error", ok]):
            with self.assertRaises(RuntimeError):
                verify(invalid, expected)

    def test_no_focus_is_a_sanitized_failure_only_for_one_canceled_case(self):
        verify = self.api["check_completion"]
        failed = "INSTRUMENTATION_RESULT: summary=FAIL SUCCESS no focus"
        canceled = "INSTRUMENTATION_CODE: 0"
        with self.assertRaisesRegex(RuntimeError, "did not gain focus"):
            verify([failed, canceled], "PASS")
        for wrong in ([failed, canceled, canceled], [failed, "INSTRUMENTATION_CODE: -1"],
                      [failed + " unexpected detail", canceled], [failed, failed, canceled]):
            with self.assertRaisesRegex(RuntimeError, "conflicting") as error:
                verify(wrong, "PASS")
            self.assertNotIn("unexpected detail", str(error.exception))

    def test_interruption_requires_portrait_before_launch_or_touch(self):
        launch = self.api["launch"]
        with patch.object(self.api["args"], "suite", "agent-trip-interrupt"):
            for setting in ("free", "lock 1", "", "lock 0\nfree"):
                calls = []
                with patch.dict(launch.__globals__, agent=True, check_target=lambda: None,
                                shell=lambda cmd: calls.append(cmd) or setting,
                                read=lambda: self.fail("Unexpected launch")):
                    with self.assertRaisesRegex(RuntimeError, "portrait"):
                        launch()
                self.assertEqual(["wm user-rotation"], calls)

    def test_home_requires_expected_focus_before_resuming_and_reading(self):
        resume = self.api["resume_preview_after_home"]
        preview = self.window.replace(".PlannerActivity", ".agent.AgentPreviewActivity")
        home = "mCurrentFocus=Window{aaaa u0 com.google.android.apps.nexuslauncher/.NexusLauncherActivity}"
        for origin in (None, self.window, preview.replace("u0", "u1")):
            with patch.dict(resume.__globals__, observed_window=origin, shell=lambda _: self.fail("Unexpected input")):
                with self.assertRaises(RuntimeError):
                    resume()
        for focus in ("", self.focus, home + "\n" + home, home.replace("u0", "u1"),
                      home.replace("nexuslauncher", "nexuslauncher.other"), home):
            calls = []

            def shell(command):
                if command == "dumpsys window | grep mCurrentFocus":
                    return focus
                calls.append(command)

            with patch.dict(resume.__globals__, observed_window=preview, shell=shell, LAUNCHER="preview",
                            check_target=lambda: calls.append("identity"),
                            read=lambda expected_window: calls.append(expected_window)), \
                    patch("time.sleep"):
                if focus == home:
                    resume()
                else:
                    with self.assertRaises(RuntimeError):
                        resume()
            expected = [self.api["guarded_input"]("input keyevent HOME", preview)]
            if focus == home:
                expected += ["identity", "preview -f 0x10200000", preview]
            self.assertEqual(calls, expected)

    def test_home_rejects_replaced_preview_window(self):
        resume = self.api["resume_preview_after_home"]
        preview = self.window.replace(".PlannerActivity", ".agent.AgentPreviewActivity")
        home = "mCurrentFocus=Window{aaaa u0 com.google.android.apps.nexuslauncher/.NexusLauncherActivity}"

        def replaced(expected_window):
            self.assertEqual(expected_window, preview)
            resume.__globals__["observed_window"] = preview.replace("ab123", "ab124")

        with patch.dict(resume.__globals__, observed_window=preview, shell=lambda _: home,
                        check_target=lambda: None, read=replaced), patch("time.sleep"):
            with self.assertRaisesRegex(RuntimeError, "window changed"):
                resume()

    def test_late_ready_marker_cannot_trigger_input_after_failure(self):
        collect = self.api["review_interruption"]
        with patch("subprocess.Popen") as popen, patch("threading.Timer"), \
                patch.dict(collect.__globals__, sleep_armed_review=lambda: self.fail("Unexpected input")):
            process = popen.return_value.__enter__.return_value
            process.stdout = [b"INSTRUMENTATION_FAILED: error\n", b"INSTRUMENTATION_STATUS: phase=LOCK_READY\n"]
            with self.assertRaisesRegex(RuntimeError, "late review marker"):
                collect(["synthetic"])

    def test_missing_runner_prevents_instrumentation(self):
        run = self.api["instrumentation"]
        with patch.dict(run.__globals__, check_target=lambda: None), patch.object(Path, "is_file", return_value=False), \
                patch("subprocess.run") as execute:
            with self.assertRaisesRegex(RuntimeError, "Missing local signed"):
                run()
            execute.assert_not_called()

    def test_requires_exact_unique_owner(self):
        parse = self.api["focused_window"]
        allowed = (self.api["PKG"],)
        self.assertEqual(parse(self.focus, allowed), self.window)
        for invalid in ("", "mCurrentFocus=null", self.focus + "\nmCurrentFocus=null",
                        self.focus + "\n" + self.focus, self.focus.replace("packlist", "packlist.extra"),
                        self.focus.replace("ab123", "x'"), self.focus.replace("dev.local.", "")):
            with self.assertRaises(RuntimeError):
                parse(invalid, allowed)

    def test_review_sleep_requires_owner_user_and_exact_planner_window(self):
        sleep = self.api["sleep_armed_review"]
        inputs = []
        for user, focus in (("1", self.focus), ("0", self.focus.replace("u0", "u1")),
                            ("0", self.focus.replace("PlannerActivity", "MainActivity")),
                            ("0", self.focus.replace("packlist", "other")),
                            ("0", self.focus + self.focus), ("0", self.focus)):
            def shell(command):
                if command == "am get-current-user":
                    return user
                if command == "dumpsys window | grep mCurrentFocus":
                    return focus
                inputs.append(command)
            with patch.dict(sleep.__globals__, check_target=lambda: None, shell=shell):
                if (user, focus) == ("0", self.focus):
                    sleep()
                else:
                    with self.assertRaises(RuntimeError):
                        sleep()
        self.assertEqual(inputs, [self.api["guarded_input"]("input keyevent KEYCODE_SLEEP", self.window)])

    def test_preview_interruption_rejects_launcher_and_ordinary_planner(self):
        sleep = self.api["sleep_armed_review"]
        inputs = []
        preview = self.focus.replace(".PlannerActivity", ".agent.AgentPreviewActivity")
        for focus in (self.focus, preview.replace("AgentPreviewActivity", "PreviewLauncher"), preview):
            def shell(command):
                if command == "am get-current-user":
                    return "0"
                if command == "dumpsys window | grep mCurrentFocus":
                    return focus
                inputs.append(command)
            with patch.dict(sleep.__globals__, agent=True, check_target=lambda: None, shell=shell):
                if focus == preview:
                    sleep()
                else:
                    with self.assertRaises(RuntimeError):
                        sleep()
        self.assertEqual(inputs, [self.api["guarded_input"]("input keyevent KEYCODE_SLEEP",
                                                           preview.split("=", 1)[1])])

    def test_review_sleep_needs_one_live_marker_and_never_retries(self):
        interrupt = self.api["review_interruption"]
        marker = b"INSTRUMENTATION_STATUS: phase=LOCK_READY\n"
        for stream in ([], [b"phase=LOCK_READY"], [marker, marker], [marker]):
            calls = []
            with patch("subprocess.Popen") as popen, patch.dict(
                    interrupt.__globals__, sleep_armed_review=lambda: calls.append("sleep")):
                process = popen.return_value.__enter__.return_value
                process.stdout = stream
                process.wait.return_value = 0
                if stream == [marker]:
                    interrupt(["test"])
                else:
                    with self.assertRaises(RuntimeError):
                        interrupt(["test"])
            self.assertEqual(calls, ["sleep"] if marker in stream else [])

    def test_each_tap_carries_the_observed_window(self):
        guard = self.api["guarded_input"]
        for invalid in (None, "", self.window + "'", self.window + "\n"):
            with self.assertRaises(RuntimeError):
                guard("input tap 1 2", invalid)
        press = self.api["press"]
        node = dict(text="Stop", enabled="true", clickable="true", bounds="[0,0][64,64]")
        with patch.dict(press.__globals__, nodes=[node], observed_window=self.window,
                        read=lambda: None, shell=lambda cmd: self.assertEqual(cmd.count(self.window), 2)):
            press("Stop", "Stop", delay=0)

    def test_preview_taps_reject_prefixes_and_untrusted_bounds_before_input(self):
        press = self.api["press"]
        label = "Approve · Check Day pass"
        target = dict(text=label, enabled="true", clickable="true", bounds="[10,30][120,100]")
        invalid = [dict(target, text=label + " and continue"), dict(target, bounds="[-10,30][120,100]"),
                   dict(target, bounds="10,30,120,100"), dict(target, bounds="[10,30][120,100] extra")]
        for bad in invalid:
            with patch.dict(press.__globals__, agent=True, nodes=[bad], observed_window=self.window,
                            shell=lambda _: self.fail("Unexpected input")):
                with self.assertRaises(RuntimeError):
                    press(label, delay=0)

    def test_stopped_message_cannot_replace_stop_before_consent(self):
        run = self.api["agent_ui"]
        labels = ["Agent Preview", "Stopped · No action pending",
                  "Sample trip · Read both rows and check Day pass once. Travel bag must stay empty. "
                  "Nothing leaves this app.", "Day pass", "Travel bag", "I consent to one local review",
                  "Allow only Dayplan (dev.local.packlist)", "Review one click"]
        screen = [dict(text=text, enabled="true", checked="false", checkable="true" if 3 <= i <= 6 else "false",
                       clickable="true" if i >= 3 else "false") for i, text in enumerate(labels)]
        with patch.dict(run.__globals__, agent=True, nodes=screen,
                        press=lambda *_, **kwargs: self.fail("Consent attempted without Stop")):
            with self.assertRaises(RuntimeError):
                run()
        check = self.api["check_preview_checklist"]
        valid = [*screen, dict(screen[-1], text="Stop")]
        check(valid, opening=False)
        for i, change in ((1, {"text": "Verified · Only Day pass changed"}),
                          (2, {"text": labels[2] + " extra"}), (5, {"checked": "true"}),
                          (6, {"text": labels[6] + " extra"}), (7, {"enabled": "false"}),
                          (8, {"clickable": "false"})):
            with self.assertRaises(RuntimeError):
                check(valid[:i] + [dict(valid[i], **change)] + valid[i+1:], opening=False)
        with self.assertRaises(RuntimeError):
            check(valid + [dict(screen[-1], text="Approve · Check Day pass")], opening=False)

    def test_review_requires_exact_disclosure_controls_and_source_values(self):
        def check(visible, opening):
            self.api["check_preview_checklist"](visible, opening, reviewing=True)
        labels = ["Agent Preview", "Stop", "Open local summary · 60 seconds", "Approve · Open trip summary",
                  "Open Trip summary in Dayplan. It will show Day pass as ready and Travel bag as still needed. "
                  "No rows change and nothing is sent.", "Day pass", "Travel bag", "I consent to one local review",
                  "Allow only Dayplan (dev.local.packlist)", "Review trip summary"]
        valid = [dict(text=text, enabled="true" if i < 7 else "false",
                      checkable="true" if 5 <= i <= 8 else "false", checked="true" if i == 5 else "false",
                      clickable="false" if i in (0, 2, 4) else "true") for i, text in enumerate(labels)]
        check(valid, opening=True)
        for wrong in (valid[:-1], valid + [valid[3]], valid + [dict(valid[3], text="Extra")]):
            with self.assertRaises(RuntimeError):
                check(wrong, opening=True)
        for i, node in enumerate(valid):
            for attr in node:
                changed = dict(node)
                changed[attr] = node[attr] + " extra" if attr == "text" else (
                    "false" if node[attr] == "true" else "true")
                with self.assertRaises(RuntimeError):
                    check(valid[:i] + [changed] + valid[i+1:], opening=True)
        with self.assertRaises(RuntimeError):
            check(valid, opening=False)

    def test_focus_loss_invalidates_old_coordinates_and_does_not_dump(self):
        read = self.api["read"]
        with patch.dict(read.__globals__, nodes=[dict(text="old")], observed_window=self.window,
                        shell=lambda _: self.focus.replace("dev.local.packlist", "other.app"),
                        run=lambda *_: self.fail("unexpected dump")):
            with self.assertRaises(RuntimeError):
                read()
            self.assertIsNone(read.__globals__["observed_window"])
            self.assertEqual(read.__globals__["nodes"], [])

    def test_diagnostics_omit_observed_labels(self):
        find = self.api["find"]
        with patch.dict(find.__globals__, nodes=[dict(text="synthetic unrelated label")]):
            with self.assertRaises(RuntimeError) as error:
                find("Stop")
            self.assertNotIn("unrelated", str(error.exception))

    def test_ordinary_runner_cannot_read_receiver(self):
        read = self.api["read"]
        with patch.dict(read.__globals__, shell=lambda _: self.fail("unexpected device access")):
            with self.assertRaises(RuntimeError):
                read(receiver=True)

    def test_receiver_comparison_converts_offset_and_rejects_changed_preview(self):
        expected = self.api["expected_delivery"]
        preview = ("Insert  content://com.android.calendar/events\n\nTitle\nCoffee\n\n"
                   "Start  2035-01-15 09:00 +05:30\nEnd    2035-01-15 09:30 +05:30\n"
                   "Asia/Kolkata\n\nDescription\n09:00–09:30  Coffee\n\nCheck times before saving.")
        self.assertIn("2052444600000 to 2052446400000 ms", expected(preview, False))
        for invalid in (preview.replace("Coffee", "Study"), preview.replace("09:30 +", "09:45 +"),
                        preview.replace("09:00–", "09:01–"), preview.replace("2035", "2034")):
            with self.assertRaises(RuntimeError):
                expected(invalid, False)

    def test_fixture_modes_require_explicit_offline_confirmation(self):
        path = Path(__file__).with_name("emulator-check.py")
        for name in ("fixture", "fixture-interrupt", "fixture-unavailable", "fixture-plan", "fixture-dialog"):
            argv = [str(path), "--serial", "emulator-5554", "--profile", ".", name]
            with patch.object(sys, "argv", argv), patch("sys.stderr"), self.assertRaises(SystemExit) as blocked:
                runpy.run_path(str(path))
            self.assertEqual(blocked.exception.code, 2)

    def test_dialog_input_requires_both_known_activities_and_calibrated_control(self):
        dialog = "Window{abc u0 dev.local.dayplan.receiver/dev.local.dayplan.receiver.SafetyDialog}"
        packing = "Window{def u0 dev.local.dayplan.sender/dev.local.packlist.MainActivity}"
        control = "[79,432][1001,558]"
        build = self.api["dialog_tap"]
        command = build(packing, dialog, control)
        self.assertEqual(2, command.count("dumpsys input"))
        self.assertIn("mCurrentFocus", command)
        for invalid in ((dialog, packing, control), (packing, dialog, ""), (None, dialog, control),
                        (packing, dialog.replace("abc", "x'"), control), (self.window, dialog, control)):
            with self.assertRaises(RuntimeError):
                build(*invalid)

    def test_restart_needs_one_new_process_and_new_preview_window(self):
        restart = self.api["restart_preview"]
        old = self.window.replace(".PlannerActivity", ".agent.AgentPreviewActivity")
        new = old.replace("ab123", "ca321")
        for before, after, returned in (("111", "222", new), ("111", "111", new), ("111", "222", old),
                                        ("", "222", new), ("111 112", "222", new), ("111", "", new),
                                        ("111", "222", self.window)):
            launches = []

            def launch():
                launches.append(1)
                restart.__globals__["observed_window"] = returned

            def shell(command):
                if command == "pidof dev.local.packlist":
                    return after if launches else before
                self.assertEqual(command, "dumpsys window | grep mCurrentFocus")
                return "mCurrentFocus=" + (returned if launches else old)

            with patch.dict(restart.__globals__, observed_window=old, shell=shell, launch=launch):
                if (before, after, returned) == ("111", "222", new):
                    restart()
                else:
                    with self.assertRaises(RuntimeError):
                        restart()
            self.assertEqual(len(launches), int(before == "111"))

    def test_recreation_is_limited_to_the_two_preview_lifecycle_suites(self):
        recreate = self.api["recreate_preview"]
        for suite, enabled, package in (("agent-trip", True, "dev.local.packlist"),
                                        ("agent-summary-recreate", False, "dev.local.packlist"),
                                        ("agent-trip-recreate", True, "other"),
                                        ("agent-summary-recreate", True, "dev.local.packlist.test")):
            with patch.object(self.api["args"], "suite", suite), \
                    patch.dict(recreate.__globals__, agent=enabled, PKG=package,
                               preview_identity=lambda _: self.fail("Unexpected fixture operation")):
                with self.assertRaisesRegex(RuntimeError, "Unexpected recreation fixture"):
                    recreate()

    def test_recreation_requires_original_activity_and_task_and_a_new_process_and_window(self):
        for suite in ("agent-trip-recreate", "agent-summary-recreate"):
            with self.subTest(suite=suite):
                self.check_recreation(suite)

    def check_recreation(self, suite):
        recreate = self.api["recreate_preview"]
        old = self.window.replace(".PlannerActivity", ".agent.AgentPreviewActivity")
        new = old.replace("ab123", "ca321")
        record = "mFocusedApp=ActivityRecord{caf3 u0 dev.local.packlist/.agent.AgentPreviewActivity t12}"
        home = "Window{aaaa u0 com.google.android.apps.nexuslauncher/.NexusLauncherActivity}"
        for case in ("success", "wrong task", "new activity", "same process", "same window",
                     "other user", "duplicate record", "wrong home", "target changed"):
            calls = []
            result = []
            current = old if case == "same window" else new

            def shell(command):
                if command == "dumpsys window | grep mCurrentFocus":
                    if "resume" in calls:
                        return "mCurrentFocus=" + current
                    if "home" in calls and case != "wrong home":
                        return "mCurrentFocus=" + home
                    return "mCurrentFocus=" + old
                if command.startswith("dumpsys window | grep 'mFocusedApp="):
                    if case == "other user":
                        return record.replace("u0", "u1")
                    if case == "duplicate record":
                        return record + "\n" + record
                    if "resume" in calls:
                        if case == "wrong task":
                            return record.replace("t12", "t13")
                        if case == "new activity":
                            return record.replace("caf3", "cab1")
                    return record
                if command == "pidof dev.local.packlist":
                    return "2" if "resume" in calls and case != "same process" else "1"
                if "input keyevent HOME" in command:
                    calls.append("home")
                elif command == "am kill --user 0 dev.local.packlist":
                    calls.append("stop")
                elif command == "preview -f 0x10200000":
                    calls.append("resume")
                else:
                    self.fail("Unexpected fixture command")

            def target():
                if case == "target changed":
                    raise RuntimeError("changed")

            with patch.object(self.api["args"], "suite", suite), patch("time.sleep"), \
                    patch.dict(recreate.__globals__, agent=True, observed_window=old, shell=shell,
                               LAUNCHER="preview", read=lambda expected_window: result.append(expected_window),
                               check_target=target):
                if case == "success":
                    recreate()
                    self.assertEqual(calls, ["home", "stop", "resume"])
                    self.assertEqual(result, [new])
                else:
                    with self.assertRaises(RuntimeError):
                        recreate()
                    self.assertEqual(result, [])
                    if case in ("other user", "duplicate record", "wrong home", "target changed"):
                        self.assertNotIn("stop", calls)

    def test_isolated_receiver_rejects_wrong_activity_before_reading(self):
        read = self.api["read"]
        recipient = self.api["RECEIVER"]
        for who in ("u1 " + recipient + "/.DraftActivity", "u0 " + recipient + "/.SafetyDialog",
                    "u0 " + recipient + "/.Other"):
            focus = "mCurrentFocus=Window{abcd " + who + "}"
            with patch.dict(read.__globals__, isolated=True, PKG=self.api["SENDER"], shell=lambda _: focus,
                            run=lambda *_: self.fail("Unexpected fixture read")):
                with self.assertRaisesRegex(RuntimeError, "fixture activity"):
                    read(receiver=True)

    def test_fixture_exit_owner_and_window_must_match(self):
        import xml.etree.ElementTree as ET
        verify = self.api["fixture_labels"]
        recipient = self.api["RECEIVER"]
        window = "Window{abc u0 " + recipient + "/.DraftActivity}"
        root = ET.fromstring('<hierarchy><node package="' + recipient + '" text="Cancel draft" '
                             'clickable="true" enabled="true" content-desc=""/></hierarchy>')
        with patch.dict(verify.__globals__, shell=lambda _: "mCurrentFocus=" + window):
            self.assertEqual(len(verify(root, window, recipient, False)), 1)
            with self.assertRaises(RuntimeError):
                verify(root, window.replace("abc", "def"), recipient, False)
            for key, value in (("enabled", "false"), ("clickable", "false"), ("text", "Canceled"),
                               ("content-desc", "Send"), ("package", "another.package")):
                with patch.dict(root[0].attrib, {key: value}), self.assertRaises(RuntimeError):
                    verify(root, window, recipient, False)

    def test_fixture_read_accepts_only_the_expected_exit_and_stable_component(self):
        read = self.api["read"]
        sender, receiver = self.api["SENDER"], self.api["RECEIVER"]
        for target, activity, exit_label in ((sender, "dev.local.packlist.PlannerActivity", "Stop"),
                                             (receiver, ".SafetyDialog", "Close test dialog"),
                                             (receiver, ".DraftActivity", "Cancel draft")):
            window = "Window{ab1 u0 " + target + "/" + activity + "}"
            tree = ('<hierarchy><node package="' + target + '" text="' + exit_label +
                    '" enabled="true" clickable="true" content-desc=""/></hierarchy>')
            with patch.object(self.api["args"], "suite", "fixture-dialog"), patch.dict(
                    read.__globals__, isolated=True, PKG=sender, run=lambda *_: tree,
                    shell=lambda _: "mCurrentFocus=" + window):
                read(receiver=target == receiver, dialog=activity == ".SafetyDialog")
                self.assertEqual(read.__globals__["observed_window"], window)
                self.assertEqual(read.__globals__["nodes"][0]["text"], exit_label)
                tree = tree.replace("</hierarchy>", '<node package="other"/></hierarchy>')
                with self.assertRaises(RuntimeError):
                    read(receiver=target == receiver, dialog=activity == ".SafetyDialog")
                self.assertIsNone(read.__globals__["observed_window"])
                self.assertFalse(read.__globals__["nodes"])

    def test_preview_refuses_unexpected_activity_or_user_before_dumping(self):
        read = self.api["read"]
        preview = self.focus.replace(".PlannerActivity", ".agent.AgentPreviewActivity")
        launcher = self.focus.replace(".PlannerActivity", ".agent.PreviewLauncher")
        for wrong in (self.focus, launcher, preview.replace("u0", "u1"), preview.replace("Activity", "Activity2")):
            with patch.dict(read.__globals__, agent=True, shell=lambda _: wrong,
                            run=lambda *_: self.fail("Unexpected tree read")):
                with self.assertRaises(RuntimeError):
                    read()

    def test_preview_rejects_wrong_user_before_package_lookup(self):
        verify = self.api["check_target"]
        for user in ("", "1", "0\n1"):
            answers = {"getprop ro.boot.qemu": "1", "am get-current-user": user}
            with patch.dict(verify.__globals__, agent=True, run=lambda *_: ".", shell=answers.__getitem__):
                with self.assertRaisesRegex(RuntimeError, "preview user"):
                    verify()

    def test_preview_checks_window_identity_before_home_return_tree(self):
        read = self.api["read"]
        window = self.window.replace(".PlannerActivity", ".agent.AgentPreviewActivity")
        with patch.dict(read.__globals__, agent=True, shell=lambda _: "mCurrentFocus=" + window,
                        run=lambda *_: self.fail("Unexpected tree read")):
            with self.assertRaisesRegex(RuntimeError, "window changed"):
                read(expected_window=window.replace("ab123", "ab124"))
            with self.assertRaisesRegex(RuntimeError, "activity"):
                read(preview_launcher=True)
            self.assertIsNone(read.__globals__["observed_window"])
            self.assertEqual(read.__globals__["nodes"], [])

    def test_preview_checks_unlabeled_controls_before_filtering_text(self):
        read = self.api["read"]
        window = self.window.replace(".PlannerActivity", ".agent.AgentPreviewActivity")
        focused = "mCurrentFocus=" + window
        plain = 'content-desc="" clickable="false" long-clickable="false" checkable="false"'

        stop = ('<node package="dev.local.packlist" text="Stop" enabled="true" clickable="true" '
                'content-desc="" long-clickable="false" checkable="false"/>')

        def tree(attrs, control=stop):
            return (f'<hierarchy><node package="dev.local.packlist" text="" {attrs}/>'
                    f'{control}<node package="dev.local.packlist" text="Day pass" {plain}/></hierarchy>')

        def observe(xml, after=None):
            focus = iter([focused, after or focused])
            with patch.dict(read.__globals__, agent=True, run=lambda *_: xml, shell=lambda _: next(focus)):
                read()
                return read.__globals__["observed_window"], [n["text"] for n in read.__globals__["nodes"]]

        self.assertEqual(observe(tree(plain)), (window, ["Stop", "Day pass"]))
        for wrong in ("", stop + stop, stop.replace("Stop", "Stopped"),
                      stop.replace('enabled="true"', 'enabled="false"'),
                      stop.replace('clickable="true"', 'clickable="false"'),
                      stop.replace('checkable="false"', 'checkable="true"')):
            with self.assertRaisesRegex(RuntimeError, "Stop"):
                observe(tree(plain, wrong))
            self.assertEqual(self.api["nodes"], [])
        for attr in ("clickable", "long-clickable", "checkable", "content-desc"):
            key = attr + ('=""' if attr == "content-desc" else '="false"')
            for bad in (plain.replace(key, "", 1), plain.replace(key, attr + '="true"', 1)):
                with self.assertRaises(RuntimeError):
                    observe(tree(bad))
        with self.assertRaises(RuntimeError):
            observe(tree(plain).replace('text="Day pass" content-desc=""',
                                        'text="Day pass" content-desc="Travel bag"'))
        with self.assertRaises(RuntimeError):
            observe(tree(plain), focused.replace("ab123", "ab124"))
        with self.assertRaises(RuntimeError):
            observe(tree(plain).replace("dev.local.packlist", "other", 1))
        self.assertEqual(self.api["nodes"], [])

    def summary_nodes(self):
        labels = ["Agent Preview", "Stop", "Verified · Trip summary matches", "Trip summary",
                  "Day pass · Ready", "Travel bag · Still needed", "Back to checklist"]
        return [dict(text=name, enabled="true", checkable="false", clickable="true" if i in (1, 6) else "false")
                for i, name in enumerate(labels)]

    def test_wrong_result_blocks_recreation_even_with_verified_status(self):
        run = self.api["agent_ui"]
        screen = self.summary_nodes()
        screen[5]["text"] = "Travel bag · Ready"
        inputs = []
        # Stub the earlier checklist interactions but exercise the actual
        # summary read-back and its position before the lifecycle operation.
        with patch.object(self.api["args"], "suite", "agent-summary-recreate"), \
                patch.dict(run.__globals__, agent=True, nodes=screen, observed_window=self.window,
                           check_preview_checklist=lambda *a, **kw: None, find=lambda _: None,
                           press=lambda *labels, **kw: inputs.append(labels),
                           recreate_preview=lambda: self.fail("Unexpected process operation"),
                           shell=lambda _: self.fail("Unexpected guest input")):
            with self.assertRaisesRegex(RuntimeError, "Unexpected summary contents"):
                run()
        self.assertEqual(inputs[-1], ("Approve · Open trip summary",))
        self.assertEqual(inputs.count(inputs[-1]), 1)

    def test_summary_requires_exact_fields_and_no_residual_controls(self):
        verify = self.api["check_trip_summary"]
        valid = self.summary_nodes()
        verify(self.window, self.window, valid)
        for wrong in (valid[:-1], valid + [valid[4]], valid + [dict(text="Allow only")],
                      valid[:4] + [valid[5], valid[4], valid[6]],
                      valid[:5] + [dict(valid[5], text="Travel bag · Ready"), valid[6]],
                      valid[:5] + [dict(valid[5], text=valid[5]["text"] + " extra"), valid[6]],
                      valid[:5] + [dict(valid[5], clickable="true"), valid[6]],
                      valid[:5] + [dict(valid[5], checkable="true"), valid[6]],
                      valid[:1] + [dict(valid[1], enabled="false")] + valid[2:]):
            with self.assertRaises(RuntimeError):
                verify(self.window, self.window, wrong)
        with self.assertRaises(RuntimeError):
            verify(self.window, self.window.replace("ab123", "ab124"), valid)

    def test_unavailable_case_restores_default_after_failed_approval(self):
        scenario = self.api["fixture_unavailable"]
        receiver = self.api["RECEIVER"]
        calls = []

        def command(value):
            calls.append(value)
            return "0"

        def press(label):
            if label == self.api["APPROVAL"]:
                raise RuntimeError("lost focus")

        states = iter(("0", "3", "0"))
        with patch.dict(scenario.__globals__, PKG=self.api["SENDER"], shell=command,
                        press=press, fixture_arm=lambda _: None, check_target=lambda: None,
                        receiver_state=lambda: next(states)):
            with self.assertRaisesRegex(RuntimeError, "lost focus"):
                scenario()
        self.assertEqual(calls, ["am get-current-user", "pm disable-user --user 0 " + receiver,
                                 "pm default-state --user 0 " + receiver])


if __name__ == "__main__":
    unittest.main()

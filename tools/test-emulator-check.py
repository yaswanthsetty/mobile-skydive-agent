"""Host-only safety tests. No ADB, device, SDK or third-party modules required."""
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

    def test_requires_exact_unique_owner(self):
        parse = self.api["focused_window"]
        allowed = (self.api["PKG"],)
        self.assertEqual(parse(self.focus, allowed), self.window)
        for invalid in ("", "mCurrentFocus=null", self.focus + "\nmCurrentFocus=null",
                        self.focus + "\n" + self.focus, self.focus.replace("packlist", "packlist.extra"),
                        self.focus.replace("ab123", "x'"), self.focus.replace("dev.local.", "")):
            with self.assertRaises(RuntimeError):
                parse(invalid, allowed)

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


if __name__ == "__main__":
    unittest.main()

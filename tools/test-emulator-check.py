"""Host-only guard tests. No Android process is started."""
import hashlib
import runpy
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

api = runpy.run_path(str(Path(__file__).with_name("emulator-check.py")))
owner = api["PKG"]
home = api["FIXTURE_HOME"]
focus = "dumpsys window | grep mCurrentFocus"
normal = f"mCurrentFocus=Window{{af u0 {home}/.NexusLauncherActivity}}"


class Preflight(unittest.TestCase):
    def setUp(self):
        self.values = {"getprop ro.build.version.sdk": "36", "getprop sys.boot_completed": "1",
                       focus: normal, "getprop ro.boot.qemu": "1", "am get-current-user": "0",
                       "settings get global airplane_mode_on": "1", "settings get global wifi_on": "0",
                       "settings get global mobile_data": "0", "ip route": "", "ip -6 route show default": "",
                       "pm list instrumentation " + owner: f"instrumentation:{owner}.test/.SafetyChecks (target={owner})",
                       "dumpsys package " + owner: ""}
        temp = TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        for package, name, flag in ((owner, "mobile-agent-emulator.apk", "HAS_CODE"),
                                    (owner + ".test", "safety-tests.apk", "HAS_CODE TEST_ONLY")):
            data = package.encode()
            (self.root / name).write_bytes(data)
            path = "/data/app/" + package + "/base.apk"
            self.values["pm path " + package] = "package:" + path
            self.values["sha256sum " + path] = hashlib.sha256(data).hexdigest() + "  " + path
            self.values["dumpsys package " + package + " | grep pkgFlags="] = flag

    def verify(self):
        def run(*parts):
            if parts == ("emu", "avd", "path"):
                return str(self.root)
            self.assertEqual(parts[0], "shell")
            return self.values[parts[1]]
        call = api["preflight"]
        with patch.dict(call.__globals__, COPIES=self.root):
            call(run, self.root)

    def test_known_windows(self):
        self.verify()
        for name in (".ui.AgentActivity", ".ui.ReviewActivity"):
            self.values[focus] = f"mCurrentFocus=Window{{af u0 {owner}/{name}}}"
            self.verify()

    def test_foreign_and_ambiguous_windows(self):
        for value in (normal.replace("u0", "u1"), normal + normal, normal.replace(".NexusLauncherActivity", ".Other"),
                      "mCurrentFocus=null", "mCurrentFocus=Window{af u0 Application Not Responding: com.android.systemui}",
                      f"mCurrentFocus=Window{{af u0 {owner}/.Other}}"):
            with patch.dict(self.values, {focus: value}), self.assertRaises(RuntimeError):
                self.verify()

    def test_every_required_property(self):
        for key in self.values:
            with self.subTest(key=key), patch.dict(self.values, {key: "unexpected" if key != "dumpsys package " + owner
                    else "android.permission.RECORD_AUDIO: granted=true"}):
                if key == "dumpsys package " + owner + " | grep pkgFlags=":
                    self.values[key] = "HAS_CODE TEST_ONLY"
                with self.assertRaises(RuntimeError):
                    self.verify()

    def test_wrong_copy(self):
        (self.root / "safety-tests.apk").write_bytes(b"stale")
        with self.assertRaises(RuntimeError):
            self.verify()


if __name__ == "__main__":
    unittest.main()

import unittest

from pathlib import Path
from tempfile import TemporaryDirectory

from restart import verify, verify_input, verify_evidence


class RestartTest(unittest.TestCase):
    def test_physical_requires_one_hardware_marker(self):
        marker = "FIRSTWORKS_PHYSICAL_PASS"
        verify_evidence(marker, True, None, None)
        for output in ("FIRSTWORKS_INPUT_PASS", marker + marker):
            with self.assertRaises(ValueError):
                verify_evidence(output, True, None, None)

    def test_capture_requires_both_current_pngs(self):
        with TemporaryDirectory() as tmp:
            directory = Path(tmp)
            for name in ("old-loom", "current-mortar", "current-loom"):
                with self.assertRaises(ValueError):
                    verify_evidence("", False, directory, "current")
                (directory / f"{name}.png").write_bytes(b"\x89PNG\r\n\x1a\n" + bytes(1024))
            verify_evidence("", False, directory, "current")
            with self.assertRaises(ValueError):
                verify_evidence("", False, directory, "current", jade=True)
            (directory / "current-loom.png").write_bytes(bytes(1024))
            with self.assertRaises(ValueError):
                verify_evidence("", False, directory, "current")

    def test_held_use_requires_progress_release_and_display(self):
        markers = ["FIRSTWORKS_INPUT_PASS grind=7 loom=grip,move,release"]
        markers.extend(f"FIRSTWORKS_{check}_PASS" for check in
                       ("STATION_DISPLAY", "SHUTTLE", "PART_MODELS", "STAGE", "HOPPER", "RELOAD", "TREATMENT_RELOAD",
                    "BARK", "FABRIC", "HEAT_MODEL", "CREATIVE", "VIEWER"))
        markers.extend(f"Firstworks JEI {category} rows 3" for category in
                       ("kiln_heating", "cooling_treatment", "barrel", "loom"))
        passed = "\n".join(markers)
        verify_input(passed)
        verify_input(passed.replace("FIRSTWORKS_SHUTTLE_PASS", "FIRSTWORKS_PHYSICAL_PASS"), physical=True)
        with self.assertRaises(ValueError):
            verify_input(passed + "FIRSTWORKS_SHUTTLE_PASS")
        for invalid in [passed.replace(marker, "") for marker in markers] + [
                passed.replace("7", "2"), passed.replace(",release", ""), passed + passed]:
            with self.assertRaises(ValueError):
                verify_input(invalid)

    def test_reopen_requires_both_markers_and_the_saved_world(self):
        saved = "FIRSTWORKS_RESTART_SAVED Firstworks-101\nFIRSTWORKS_VIEWER_PASS"
        world = verify(saved, "write")
        loaded = saved.replace("SAVED", "PASS")
        self.assertEqual(world, verify(loaded, "read", world))
        for invalid in (saved, loaded.replace("101", "102"), loaded.splitlines()[0], loaded + loaded):
            with self.assertRaises(ValueError):
                verify(invalid, "read", world)

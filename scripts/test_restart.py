import unittest

from restart import verify, verify_input


class RestartTest(unittest.TestCase):
    def test_held_use_requires_progress_release_and_display(self):
        markers = ["FIRSTWORKS_INPUT_PASS grind=7 loom=grip,move,release"]
        markers.extend(f"FIRSTWORKS_{check}_PASS" for check in
                       ("STATION_DISPLAY", "PART_MODELS", "STAGE", "HOPPER", "RELOAD", "TREATMENT_RELOAD",
                    "BARK", "FABRIC", "HEAT_MODEL", "VIEWER"))
        passed = "\n".join(markers)
        verify_input(passed)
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

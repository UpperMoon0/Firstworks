import unittest

from restart import verify


class RestartTest(unittest.TestCase):
    def test_reopen_requires_both_markers_and_the_saved_world(self):
        saved = "FIRSTWORKS_RESTART_SAVED Firstworks-101\nFIRSTWORKS_VIEWER_PASS"
        world = verify(saved, "write")
        loaded = saved.replace("SAVED", "PASS")
        self.assertEqual(world, verify(loaded, "read", world))
        for invalid in (saved, loaded.replace("101", "102"), loaded.splitlines()[0], loaded + loaded):
            with self.assertRaises(ValueError):
                verify(invalid, "read", world)

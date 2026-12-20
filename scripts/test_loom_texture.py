import unittest

import port


class LoomTextureTest(unittest.TestCase):
    def test_sheets_and_centered_box_faces(self):
        for legacy in (True, False):
            models = port.loom_parts(legacy)
            cloth = models["woven_cloth"]["elements"][0]
            self.assertEqual(set(cloth["faces"]), {"north", "south"})
            self.assertEqual(cloth["faces"]["north"]["uv"], [16, 0, 0, 16])
            self.assertAlmostEqual(cloth["to"][2] - cloth["from"][2], .032)
            warp = models["warp_a_12"]["elements"][0]
            self.assertEqual(set(warp["faces"]), {"north", "south"})
            for name in ("loom_shuttle", "shuttle_thread", "loose_weft", "loom_beater"):
                for box in models[name]["elements"]:
                    self.assertEqual(len(box["faces"]), 6)
                    for side, face in box["faces"].items():
                        u0, v0, u1, v1 = face["uv"]
                        self.assertAlmostEqual(u0 + u1, 16)
                        self.assertAlmostEqual(v0 + v1, 16)
                        x = 2 if side in ("east", "west") else 0
                        y = 2 if side in ("up", "down") else 1
                        self.assertAlmostEqual(abs(u0 - u1), box["to"][x] - box["from"][x])
                        self.assertAlmostEqual(abs(v0 - v1), box["to"][y] - box["from"][y])

import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import Mock

from dedicated import verify_client, wait_for


class DedicatedProofTest(unittest.TestCase):
    def test_rejects_integrated_or_wrong_server(self):
        for output in ["FIRSTWORKS_VIEWER_PASS", "FIRSTWORKS_DEDICATED_PASS 50123", "BUILD SUCCESSFUL"]:
            with self.assertRaises(ValueError):
                verify_client(output, 5012)
        verify_client("[client] FIRSTWORKS_DEDICATED_PASS 5012", 5012)

    def test_zero_exit_without_server_readiness_is_failure(self):
        with TemporaryDirectory() as root:
            log = Path(root) / "server.log"
            log.write_text("BUILD SUCCESSFUL")
            process = Mock()
            process.poll.return_value = 0
            with self.assertRaises(RuntimeError):
                wait_for(process, log, "Done")
            process.poll.return_value = None
            log.write_text("Done (1.0s)")
            wait_for(process, log, "Done")

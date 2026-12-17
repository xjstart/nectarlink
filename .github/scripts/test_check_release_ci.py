# SPDX-License-Identifier: GPL-3.0-or-later
import unittest
from unittest.mock import patch

from check_release_ci import BUILDS, check


class ReleaseGateTests(unittest.TestCase):
    run_data = dict(id=42, event="push", head_branch="main", head_sha="tagged", conclusion="success")

    @patch("check_release_ci.api")
    def test_requires_green_push_on_exact_commit(self, api):
        for change in ({"head_sha": "ancestor"}, {"head_branch": "other"}, {"event": "pull_request"},
                       {"conclusion": None}, {"conclusion": "failure"}):
            with self.subTest(change=change), self.assertRaises(SystemExit):
                api.return_value = {"workflow_runs": [self.run_data | change]}
                check("tagged")
        api.return_value = {"workflow_runs": []}
        with self.assertRaises(SystemExit):
            check("tagged")

    @patch("check_release_ci.api")
    def test_green_run_needs_real_builds(self, api):
        runs = {"workflow_runs": [self.run_data]}
        jobs = [{"name": name, "conclusion": "success"} for name in BUILDS]
        api.side_effect = [runs, {"jobs": jobs}]
        check("tagged")
        for job in jobs:
            if job["name"] == "Android app":
                job["conclusion"] = "skipped"
        api.side_effect = [runs, {"jobs": jobs}]
        with self.assertRaisesRegex(SystemExit, "Android app"):
            check("tagged")

    @patch("check_release_ci.api")
    def test_macos_opt_out_still_requires_all_other_builds(self, api):
        runs = {"workflow_runs": [self.run_data]}
        jobs = [{"name": name, "conclusion": "success"} for name in BUILDS if not name.startswith("macOS")]
        api.side_effect = [runs, {"jobs": jobs}]
        with self.assertRaisesRegex(SystemExit, "macOS app"):
            check("tagged")
        api.side_effect = [runs, {"jobs": jobs}]
        check("tagged", macos=False)
        api.side_effect = [runs, {"jobs": [job for job in jobs if job["name"] != "Android app"]}]
        with self.assertRaisesRegex(SystemExit, "Android app"):
            check("tagged", macos=False)

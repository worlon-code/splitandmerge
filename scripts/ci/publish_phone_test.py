"""Puts the test app for a real phone on the branch test/redesign-app, with its test and the videos for it.

Runs in GitHub Actions, with the token of the job in GITHUB_TOKEN.
usage: publish_phone_test.py <folder with the app and samples.tar.xz>
"""
import os
import pathlib
import sys

from branch_files import save

made, here, sha = pathlib.Path(sys.argv[1]), pathlib.Path(__file__).parent, os.environ["GITHUB_SHA"]
note = f"""A test build of the redesign, made from {sha}, and the test that drives it on a phone.

It installs beside Video Splitter as "Splitter redesign" and shares nothing with it. The videos in
samples.tar.xz are made up. How to run it: see the top of phone_test.py.
"""
files = {x: here / x for x in ("phone_test.py", "app_walkthrough.py", "mkv_facts.py")}
files |= {x: made / x for x in ("splitter-redesign.apk", "samples.tar.xz")}
save("test/redesign-app", {"README.md": note, **files}, f"Test app and phone test of {sha[:7]}")

"""Saves the test pictures of the screens on the branch test-pictures.

Only the pictures named look_* are taken. The tests draw them from made-up names, so nothing private can be in
them. Runs in GitHub Actions, with the token of the job in GITHUB_TOKEN.
usage: save_pictures.py <folder with the pictures>
"""
import os
import pathlib
import sys

from branch_files import save

pictures = sorted(pathlib.Path(sys.argv[1]).rglob("look_*.png"))
if not pictures:
    sys.exit("No pictures were found")
sha = os.environ["GITHUB_SHA"]
note = f"Pictures that the device tests drew of the app's screens.\nAll names in them are made up.\nMade from {sha}.\n"
save("test-pictures", {"README.md": note, **{f"looks/{x.name}": x for x in pictures}}, f"Test pictures of {sha[:7]}")

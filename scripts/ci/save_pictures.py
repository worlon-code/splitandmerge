"""Saves the test pictures of the screens on the branch test-pictures.

Only the pictures named look_* are taken. The tests draw them from made-up names, so nothing private can be in
them. Runs in GitHub Actions, with the token of the job in GITHUB_TOKEN.
usage: save_pictures.py <folder with the pictures>
"""
import base64
import json
import os
import pathlib
import sys
import time
import urllib.error
import urllib.request

BRANCH = "test-pictures"
REPO = f"{os.environ['GITHUB_API_URL']}/repos/{os.environ['GITHUB_REPOSITORY']}"


def api(path, data=None, method=None):
    request = urllib.request.Request(
        REPO + path,
        data=json.dumps(data).encode() if data is not None else None,
        method=method,
        headers={"Authorization": f"Bearer {os.environ['GITHUB_TOKEN']}", "Accept": "application/vnd.github+json"},
    )
    # GitHub now and then answers 502 to a list this long
    for wait in (5, 15, 40, None):
        try:
            with urllib.request.urlopen(request, timeout=60) as answer:
                return json.load(answer)
        except urllib.error.HTTPError as e:
            if e.code < 500 or wait is None:
                raise
            time.sleep(wait)


def main():
    pictures = sorted(pathlib.Path(sys.argv[1]).rglob("look_*.png"))
    if not pictures:
        sys.exit("No pictures were found")
    tree = []
    for picture in pictures:
        blob = api("/git/blobs", {"content": base64.b64encode(picture.read_bytes()).decode(), "encoding": "base64"})
        tree.append({"path": f"looks/{picture.name}", "mode": "100644", "type": "blob", "sha": blob["sha"]})
    note = f"Pictures that the device tests drew of the app's screens.\nAll names in them are made up.\nMade from {os.environ['GITHUB_SHA']}.\n"
    tree.append({"path": "README.md", "mode": "100644", "type": "blob", "content": note})
    # The branch holds the newest set, and its history the older ones
    try:
        parents = [api(f"/git/ref/heads/{BRANCH}")["object"]["sha"]]
    except urllib.error.HTTPError as e:
        if e.code != 404:
            raise
        parents = []
    commit = api("/git/commits", {
        "message": f"Test pictures of {os.environ['GITHUB_SHA'][:7]}",
        "tree": api("/git/trees", {"tree": tree})["sha"],
        "parents": parents,
    })["sha"]
    if parents:
        api(f"/git/refs/heads/{BRANCH}", {"sha": commit}, "PATCH")
    else:
        api("/git/refs", {"ref": f"refs/heads/{BRANCH}", "sha": commit})
    print(f"{len(pictures)} pictures saved on {BRANCH} as {commit[:7]}")


main()

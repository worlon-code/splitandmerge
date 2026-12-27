"""Puts files on a branch of their own, from GitHub Actions, with the token of the job in GITHUB_TOKEN."""
import base64
import json
import os
import pathlib
import urllib.error
import urllib.request

REPO = f"{os.environ['GITHUB_API_URL']}/repos/{os.environ['GITHUB_REPOSITORY']}"


def api(path, data=None, method=None):
    request = urllib.request.Request(
        REPO + path,
        data=json.dumps(data).encode() if data is not None else None,
        method=method,
        headers={"Authorization": f"Bearer {os.environ['GITHUB_TOKEN']}", "Accept": "application/vnd.github+json"},
    )
    with urllib.request.urlopen(request, timeout=600) as answer:
        return json.load(answer)


def save(branch, files, message):
    """[files] is a text or a path for each name. The branch holds the newest set, and its history the older ones."""
    tree = []
    for name, content in files.items():
        entry = {"path": name, "mode": "100644", "type": "blob"}
        if isinstance(content, pathlib.Path):
            data = base64.b64encode(content.read_bytes()).decode()
            entry["sha"] = api("/git/blobs", {"content": data, "encoding": "base64"})["sha"]
        else:
            entry["content"] = content
        tree.append(entry)
    try:
        parents = [api(f"/git/ref/heads/{branch}")["object"]["sha"]]
    except urllib.error.HTTPError as e:
        if e.code != 404:
            raise
        parents = []
    commit = api("/git/commits", {"message": message, "tree": api("/git/trees", {"tree": tree})["sha"], "parents": parents})["sha"]
    if parents:
        api(f"/git/refs/heads/{branch}", {"sha": commit}, "PATCH")
    else:
        api("/git/refs", {"ref": f"refs/heads/{branch}", "sha": commit})
    print(f"{len(files)} files saved on {branch} as {commit}")

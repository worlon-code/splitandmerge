#!/bin/bash
# Puts the test app for a real phone on the branch test/redesign-app, with its test and the videos for it.
# Runs in GitHub Actions, with the token of the job in GITHUB_TOKEN.
# usage: publish_phone_test.sh <folder with the app and samples.tar.xz>
set -euo pipefail
branch=test/redesign-app
here=$(cd "$(dirname "$0")" && pwd)
made=$(cd "$1" && pwd)
cd "$(mktemp -d)"
git init -q
git remote add origin "https://x-access-token:${GITHUB_TOKEN}@github.com/${GITHUB_REPOSITORY}.git"
# The branch keeps its older sets
if git fetch -q --depth 1 origin "$branch"; then git reset -q --soft FETCH_HEAD; fi
cp "$here"/{phone_test,app_walkthrough,mkv_facts}.py "$made"/{splitter-redesign.apk,samples.tar.xz} .
# Windows must not change the line ends, or the sums below don't match
echo "* -text" > .gitattributes
cat > README.md <<TEXT
A test build of the redesign, made from ${GITHUB_SHA}, and the test that drives it on a phone.

It installs beside Video Splitter as "Splitter redesign" and shares nothing with it. The videos in
samples.tar.xz are made up. How to run it: see the top of phone_test.py.
TEXT
sums=$(sha256sum -- *)
echo "$sums" | tee SHA256SUMS
git add -A
git -c user.name="github-actions[bot]" -c user.email="41898282+github-actions[bot]@users.noreply.github.com" \
  commit -q -m "Test app and phone test of ${GITHUB_SHA:0:7}"
git push -q origin "HEAD:refs/heads/$branch"
git rev-parse HEAD

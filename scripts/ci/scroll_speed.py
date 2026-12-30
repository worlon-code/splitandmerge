#!/usr/bin/env python3
"""Times scrolling on a connected phone, from Android's own count of the app's frames.

It opens each page of the installed test app, flings it down and up, and prints how many frames came late.
It changes no setting and opens no file. Give the page names after the script to time only those.
"""
import os
import re
import sys
import time

os.environ["REAL_PHONE"] = "1"
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import app_walkthrough as app  # noqa: E402

app.SIZE = tuple(map(int, re.findall(r"(\d+)x(\d+)", app.shell("wm size"))[-1]))
W, H = app.SIZE
PAGES = {
    "Home": [], "Jobs": [("Jobs",)], "Settings": [("Settings",)],
    "Help": [("Settings",), ("How to use",)],
    "Logs": [("Settings",), ("Diagnostic logs", "Logs")],
    "Licences": [("Settings",), ("Open source licences", "Licences")],
    "Rules": [("Settings",), ("Cleanup rules", "Title cleanup rules")],
}


def tap_one(labels):
    for _ in range(8):
        found = next((n for n in map(app.find, labels) if n), None)
        if found:
            return app.tap_node(found)
        app.scroll()
    raise LookupError(f"none of {labels} is on the page")


def fling(times=8):
    # Quick and short, like a thumb, and kept off the edges that belong to Android
    for down in [True] * times + [False] * times:
        a, b = (int(H * .70), int(H * .35)) if down else (int(H * .35), int(H * .70))
        app.shell(f"input swipe {W // 2} {a} {W // 2} {b} 90")
        time.sleep(0.45)


def frames():
    said = app.shell(f"dumpsys gfxinfo {app.PKG}")

    def number(pattern):
        hit = re.search(pattern, said)
        return int(hit[1]) if hit else -1

    total = number(r"Total frames rendered: (\d+)")
    bars = [(int(a), int(b)) for a, b in re.findall(r"(\d+)ms=(\d+)", (re.search(r"^HISTOGRAM:.*", said, re.M) or [""])[0])]
    late = re.search(r"Janky frames: (\d+) \(([\d.]+)%\)", said)
    return (f"{total} frames, late {late[1] if late else '?'} ({late[2] if late else '?'}%), "
            f"half within {number(r'50th percentile: (\d+)ms')} ms, 90% {number(r'90th percentile: (\d+)ms')}, 95% {number(r'95th percentile: (\d+)ms')}, "
            f"99% {number(r'99th percentile: (\d+)ms')}, over 16 ms {sum(n for ms, n in bars if ms > 16)}, "
            f"over 33 ms {sum(n for ms, n in bars if ms > 33)}, over 100 ms {sum(n for ms, n in bars if ms > 100)}, "
            f"missed deadline {number(r'Number Frame deadline missed: (\d+)')}, slow UI {number(r'Number Slow UI thread: (\d+)')}, "
            f"slow draw {number(r'Number Slow issue draw commands: (\d+)')}")


def main():
    print("BUILD", " ".join(re.findall(r"versionName=\S+|pkgFlags=\[[^\]]*\]", app.shell(f"dumpsys package {app.PKG}"))[:2]))
    print("COMPILED", " | ".join(re.findall(r"\[status=[^\]]*\](?:\s*\[reason=[^\]]*\])?", app.shell(f"dumpsys package dexopt | grep -A6 'package:\\?\\s*\\[\\?{app.PKG}\\b'"))[:3]))
    print("SCREEN", W, H, " ".join(re.findall(r"renderFrameRate [\d.]+|mActiveRenderFrameRate=[\d.]+", app.shell("dumpsys display"))[:1]), flush=True)
    for name in sys.argv[1:] or PAGES:
        try:
            app.start()
            if app.find("Do you like Video Splitter?"):  # asked once after an update
                print("STAR the question came up", flush=True)
                app.tap("Not now")
            for labels in PAGES[name]:
                tap_one(labels)
            time.sleep(2)
            # The first time is the one a person sees, the second shows the page once everything is loaded
            for turn in ("first", "again"):
                app.shell(f"dumpsys gfxinfo {app.PKG} reset")
                fling()
                print(f"SCROLL {name} {turn}: {frames()}", flush=True)
        except Exception as e:
            print(f"SCROLL {name}: not timed, {e!r}"[:400], flush=True)


main()

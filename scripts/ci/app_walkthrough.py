#!/usr/bin/env python3
"""Drives the installed debug app on an emulator the way a person would.

It taps through every screen on a phone layout and a tablet layout, prints the
text each screen shows, saves a screenshot of each, runs real split, merge,
byte-exact, default-track and rename jobs through the system file picker, and
checks the files they produce with ffprobe on the host.

Needs on the host: adb, ffmpeg, ffprobe, mkvmerge. Prints one line per check:
  CHECK PASS|FAIL <name> : <detail>
The exit code is always 0 unless --strict is passed, so a finding does not hide
the rest of the run.
"""
import base64
import hashlib
import json
import os
import re
import subprocess
import sys
import time
import traceback
import xml.etree.ElementTree as ET
from shlex import quote

PKG = os.environ.get("APP_ID", "com.splitandmerge.mkvslice.debug")
ACT = "com.splitandmerge.mkvslice.MainActivity"
WORK = "walkthrough"
SHOTS = os.path.join(WORK, "screenshots")
# These names sort first, so the picker shows them without scrolling
DEV = "/sdcard/AA_In"
OUT = "/sdcard/AA_Out"
# On somebody's own phone (phone_test.py) nothing of theirs may be printed, photographed or changed
PHONE = os.environ.get("REAL_PHONE") == "1"
results = []


def sh(*a, timeout=120):
    try:
        r = subprocess.run(a, capture_output=True, encoding="utf-8", timeout=timeout, errors="replace")
        return r.stdout + (r.stderr if r.returncode else "")
    except subprocess.TimeoutExpired:
        return "TIMEOUT"
    except FileNotFoundError:
        return ""  # the computer that a phone is connected to has only adb


def adb(*a, timeout=120):
    return sh("adb", *a, timeout=timeout)


def shell(cmd, timeout=120):
    return adb("shell", cmd, timeout=timeout)


def pull(path, dst, timeout=600):
    """Copies a file from the phone. On Android 16 "adb pull" at times leaves one out, so that one is read another way."""
    if os.path.exists(dst):
        os.remove(dst)
    said = adb("pull", path, dst, timeout=timeout)
    size = shell(f"stat -c %s {quote(path)}").strip()
    if os.path.exists(dst) and str(os.path.getsize(dst)) == size:
        return
    print("  adb pull:", said.strip()[-300:], flush=True)
    with open(dst, "wb") as f:
        subprocess.run(["adb", "exec-out", "cat " + quote(path)], stdout=f, timeout=timeout)
    got = os.path.getsize(dst)
    if str(got) != size:
        print(f"  the copy has {got} bytes, and the file {size}")


def check(name, ok, detail=""):
    results.append((name, ok, detail))
    print(f"CHECK {'PASS' if ok else 'FAIL'} {name} : {detail}", flush=True)
    return ok


class Node:
    def __init__(self, n):
        self.text = n.get("text") or ""
        self.desc = n.get("content-desc") or ""
        self.cls = (n.get("class") or "").split(".")[-1]
        self.pkg = n.get("package") or ""
        self.rid = n.get("resource-id") or ""
        self.enabled = n.get("enabled") == "true"
        self.checked = n.get("checked") == "true"
        self.clickable = n.get("clickable") == "true"
        self.b = list(map(int, re.findall(r"-?\d+", n.get("bounds") or "0 0 0 0")))

    @property
    def xy(self):
        return (self.b[0] + self.b[2]) // 2, (self.b[1] + self.b[3]) // 2

    @property
    def label(self):
        return self.text or self.desc


last_dump_note = None


def nodes():
    global last_dump_note
    for _ in range(4):
        raw = adb("exec-out", "uiautomator", "dump", "/dev/tty", timeout=40)
        i, j = raw.find("<?xml"), raw.rfind("</hierarchy>")
        if i >= 0 and j > 0:
            try:
                return [Node(n) for n in ET.fromstring(raw[i:j + 12]).iter("node")]
            except ET.ParseError:
                pass
        time.sleep(1)
    note = " ".join(raw.split())[-200:] + " | " + " ".join(shell("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'").split())
    if note != last_dump_note:  # the screen can't be read, for example while something keeps moving
        print("  no screen tree:", note, flush=True)
        last_dump_note = note
    return []


# The words of Android's own pages, and the names of the test's files. The rest there belongs to the phone's owner
KNOWN = re.compile(r"(AA_|(endless_smooth|My[. ]Show|One\.Movie|Two\.Movie|defaults|gone|slow|other|quick|av1|batch\d|busy|twice|closed|deep)\b).*"
                   r"|rename|smooth|empty|inner|Use this folder|Allow|Don.t allow|Deny|Open|Select|Cancel|Show roots|List view|No items", re.I)


def texts(ns=None):
    ns = [n for n in (ns if ns is not None else nodes()) if n.label]
    return [n.label for n in ns if not PHONE or n.pkg == PKG or KNOWN.fullmatch(n.label)]


def find(label, ns=None, contains=False, last=False):
    hit = [n for n in (ns if ns is not None else nodes())
           if n.b[2] > n.b[0] and n.b[3] > n.b[1]
           and any((label.lower() in v.lower()) if contains else (label.lower() == v.lower())
                   for v in (n.text, n.desc) if v)]
    return (hit[-1] if last else hit[0]) if hit else None


def wait(label, secs=15, contains=False):
    end = time.time() + secs
    while time.time() < end:
        n = find(label, contains=contains)
        if n:
            return n
        time.sleep(0.6)
    return None


def tap_node(n):
    shell(f"input tap {n.xy[0]} {n.xy[1]}")
    time.sleep(1.0)


def scroll(down=True):
    w, h = SIZE
    a, b = (int(h * .72), int(h * .30)) if down else (int(h * .30), int(h * .72))
    shell(f"input swipe {w // 2} {a} {w // 2} {b} 350")
    time.sleep(0.7)


def tap(label, secs=12, contains=False, scrolls=0, last=False):
    n = wait(label, secs, contains)
    for _ in range(scrolls):
        if n:
            break
        scroll()
        n = find(label, contains=contains)
    if not n:
        raise LookupError(f"'{label}' is not on the screen; it shows {texts()[:40]}")
    if last:
        n = find(label, contains=contains, last=True) or n
    tap_node(n)
    return n


def why_nothing_opened(n):
    """After a tap that changed nothing: which windows are in its place, and what Android and the app said about it."""
    print("  the tap changed nothing:", n.label, n.b, flush=True)
    for line in re.findall(r"\d+: name='.*", shell("dumpsys input")):
        name = re.search(r"name='([^']*)", line)[1]
        print("    window", name[:70], *re.findall(r"(?:inputConfig|frame|touchableRegion)=\S+", line)[:3], flush=True)
    said = re.compile(r"START u0|Exception|Couldn't open|documentsui|Displayed|dropping event|not responding", re.I)
    for line in [l for l in adb("logcat", "-d", "-v", "brief", "-t", "1500").splitlines() if said.search(l) and (not PHONE or PKG in l)][-25:]:
        print("   ", line[:260], flush=True)


def tap_away(label, page, secs=8):
    """Taps a button that has to leave a page. A slow emulator can lose a tap, so it's tapped once more, and the log says so."""
    for again in (False, True):
        n = tap(label, 5)
        end = time.time() + secs
        while time.time() < end:
            if page not in texts():
                return True
            time.sleep(0.6)
        why_nothing_opened(n)
    return False


def back():
    shell("input keyevent 4")
    time.sleep(1.0)


def shot(name, ns=None):
    os.makedirs(SHOTS, exist_ok=True)
    if PHONE and not any(n.pkg == PKG for n in (ns or nodes())):
        return
    with open(os.path.join(SHOTS, name + ".png"), "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)


def screen(name, scrolls=0):
    """Prints and photographs the current screen, then returns every text on it."""
    seen = []
    for i in range(scrolls + 1):
        ns = nodes()
        shot(f"{name}{'' if i == 0 else '_' + str(i)}", ns)
        new = [t for t in texts(ns) if t not in seen]
        seen += new
        if i < scrolls:
            scroll()
    print(f"SCREEN {name} | " + " | ".join(t.replace("\n", " / ") for t in seen), flush=True)
    return seen


def start(clear=False):
    shell(f"am force-stop {PKG}")
    if clear:
        shell(f"pm clear {PKG}")
    for _ in range(4):
        shell(f"am start -W -n {PKG}/{ACT}")
        # Two looks: the home screen can still take over a moment after the app opened, and in between nothing is resumed
        looks = []
        for _ in range(2):
            time.sleep(2)
            looks.append(shell("dumpsys activity activities | grep -m1 -i resumedactivity").strip().lower())
        if all(top and "launcher" not in top for top in looks):
            break
        # Just after the start of Android its home screen can come up over the app. A crash is found elsewhere
        print("  the home screen came up over the app; opening it again")
        shell("input keyevent 4")
        time.sleep(5)
    if clear and int(shell("getprop ro.build.version.sdk").strip() or 0) >= 33:
        asks = wait("Allow", 10) is not None
        if not results_ok("first start: Android asks about notifications"):
            check("first start: Android asks about notifications", asks, "")
    if clear and find("Allow"):  # Android 13 and later ask about notifications
        screen("00_notifications")
        tap("Allow")
    n = find("Interrupted Change Detected")
    if n:
        screen("00_interrupted_change")
        tap("Dismiss")


looked_for_crashes = "01-01 00:00:00.000"


def crashed(name):
    global looked_for_crashes
    since, looked_for_crashes = looked_for_crashes, shell("date '+%m-%d %H:%M:%S.000'").strip()
    log = adb("logcat", "-d", "-b", "crash", *(("-T", since) if PHONE else ()))
    if not PHONE:
        adb("logcat", "-c", "-b", "crash")
    if ("FATAL EXCEPTION" in log or "Fatal signal" in log) and (PKG in log or not PHONE and ".mkvslice.debug" in log):
        # A native crash says why at the top and has a long list of calls under it
        why = [x[31:] for x in log.splitlines() if re.search(r"signal|Abort message|FATAL|Exception|Error|#[01][0-9] pc|at com.splitandmerge|at kotlin.collections", x)]
        print("CRASH " + name + "\n" + "\n".join(x[:300] for x in why[:45]) + "\n...\n" + log[-1200:], flush=True)
        check(name + ": no crash", False, "the app crashed")
    if f"ANR in {PKG}" in adb("logcat", "-d", *(("-T", since) if PHONE else ()), "-s", "ActivityManager:E"):
        check(name + ": app keeps responding", False, "Android reported that the app stopped responding")


# ---- system file picker -------------------------------------------------------

def storage_names():
    """What the picker can call the device's own storage."""
    if not PHONE:
        return "sdk_gphone", "Android SDK built", "Internal storage", "sdk_"
    names = [shell(x).strip() for x in ("settings get global device_name", "getprop ro.product.marketname", "getprop ro.product.model")]
    return (*[x for x in names if x and x != "null"], "Internal storage", "sdk_gphone")


def picker_root(folder):
    """Opens the device storage root in the picker, where the test folders are."""
    wait("Show roots", 12)
    if in_list(folder, 3):
        return
    for attempt in range(3):
        n = find("Show roots")
        if n:
            tap_node(n)
        else:  # opened inside a folder: go up through the path bar
            n = next((x for x in nodes() if x.rid.endswith("breadcrumb_text") and any(k in x.label for k in storage_names())), None)
            if n:
                shell(f"input swipe {n.xy[0]} {n.xy[1]} {n.xy[0]} {n.xy[1]} 60")
                if in_list(folder, 5):
                    return
        end = time.time() + 6
        while time.time() < end:
            # The path bar behind the drawer repeats the storage name; the drawer's own entries are titles
            every = nodes()
            ns = [x for x in every if x.rid.endswith("id/title")]
            # The storage is also the entry that says how much is free
            free = next((x for x in every if x.rid.endswith("id/summary") and re.search(r"\d.*\bfree\b", x.text)), None)
            above = [x for x in ns if free and x.b[1] < free.b[1]]
            for key in (*storage_names(), None):
                hit = find(key, ns, contains=True) if key else above[-1] if above else None
                if hit:
                    tap_node(hit)
                    if in_list(folder, 5):
                        return
            time.sleep(0.6)
    raise LookupError(f"'{folder}' can't be reached in the picker; it shows {texts()[:40]}")


def in_list(p, secs=6):
    """A file or folder in the picker's list, not the same name in its path bar."""
    end = time.time() + secs
    while True:
        ns = nodes()
        n = find(p, [x for x in ns if x.rid.endswith("id/title")])
        if n or time.time() > end:
            return n
        time.sleep(0.6)


def open_item(n, attempt):
    """Opens a row of the picker. The picker of some Android versions ignores a very short tap on the name."""
    x, y = n.xy
    if attempt == 3 and find("List view"):
        tap_node(find("List view"))
        x, y = (in_list(n.label) or n).xy
    if attempt % 3 == 0:
        shell(f"input tap {x} {y}")
    elif attempt % 3 == 1:
        shell(f"input swipe {x} {y} {x} {y} 90")
    else:
        # The whole row or tile that holds the name
        boxes = [r for r in nodes() if r.rid.endswith("id/item_root")
                 and r.b[0] <= x <= r.b[2] and r.b[1] <= y <= r.b[3]]
        r = boxes[0].b if boxes else n.b
        shell(f"input swipe {(r[0] + r[2]) // 2} {(r[1] + r[3]) // 2} {(r[0] + r[2]) // 2} {(r[1] + r[3]) // 2} 90")
    time.sleep(1.2)
    print("  tapped", n.label, n.b, "attempt", attempt + 1)


def picker_open(*path):
    """Opens each name in turn. A last name with an extension is a file, the others are folders."""
    for p in path:
        for attempt in range(4):
            n = in_list(p)
            for _ in range(3):
                if n:
                    break
                scroll()
                n = in_list(p, 0)
            if not n:
                raise LookupError(f"'{p}' is not in the picker; it shows {texts()[:40]}")
            time.sleep(0.8)  # the list moves down when the picker adds its notice on top
            n = in_list(p, 2) or n
            open_item(n, attempt)
            if "." in p:
                break
            time.sleep(1.0)
            if not in_list(p, 0):
                break
        else:
            for x in [] if PHONE else nodes():
                print("  NODE", x.rid.split("/")[-1], x.cls, repr(x.label), x.b, "clickable" if x.clickable else "")
            print("  WINDOW", shell("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'"), SIZE)
            raise LookupError(f"'{p}' did not open in the picker; it shows {texts()[:40]}")


def pick_file(folder, name):
    picker_root(folder)
    picker_open(folder, name)
    time.sleep(1.5)


def pick_files(folder, names):
    picker_root(folder)
    picker_open(folder)
    pick_in_list(names)


def pick_in_list(names):
    """Marks each name in the folder that is open, and opens them."""
    for i, name in enumerate(names):
        n = in_list(name)
        if not n:
            scroll()
            n = in_list(name, 1)
        if not n:
            raise LookupError(f"'{name}' is not in the picker; it shows {texts()[:40]}")
        x, y = n.xy
        if i == 0:
            shell(f"input swipe {x} {y} {x} {y} 900")
        else:
            shell(f"input tap {x} {y}")
        time.sleep(0.8)
    n = wait("Open", 5) or wait("Select", 3)
    if not n:
        raise LookupError(f"no Open button in the picker; it shows {texts()[:40]}")
    tap_node(n)
    time.sleep(1.5)


def pick_folder(folder):
    picker_root(folder)
    picker_open(folder)
    use_this_folder()


def use_this_folder():
    n = wait("USE THIS FOLDER", 6, contains=True)
    if not n:
        raise LookupError(f"no 'Use this folder' button; it shows {texts()[:40]}")
    tap_node(n)
    n = wait("ALLOW", 6)
    if n:
        tap_node(n)
    time.sleep(1.5)


# ---- media helpers ------------------------------------------------------------

def make_samples():
    os.makedirs(WORK, exist_ok=True)
    s = os.path.join(WORK, "s.srt")
    with open(s, "w") as f:
        f.write("1\n00:00:01,000 --> 00:00:03,000\nhello\n\n2\n00:00:14,000 --> 00:00:16,500\n"
                "across the cut\n\n3\n00:00:40,000 --> 00:00:42,000\nend\n")
    src = os.path.join(WORK, "src.mkv")
    tmp = os.path.join(WORK, "tmp.mkv")
    ff("-f", "lavfi", "-i", "testsrc2=s=320x180:r=24000/1001:d=45", "-f", "lavfi", "-i", "sine=440:d=45",
       "-f", "lavfi", "-i", "sine=880:d=45", "-i", s, "-i", s, "-map", "0", "-map", "1", "-map", "2",
       "-map", "3", "-map", "4", "-c:v", "libx264", "-g", "72", "-bf", "3", "-c:a", "aac", "-c:s", "srt",
       "-metadata:s:a:0", "language=jpn", "-metadata:s:a:1", "language=eng",
       "-metadata:s:s:0", "language=eng", "-metadata:s:s:1", "language=hin", tmp)
    # mkvmerge gives the usual layout of files people have: flags left out, spare room after the tracks.
    print(sh("mkvmerge", "-q", "-o", src, "--default-track-flag", "1:1", "--default-track-flag", "2:1",
             "--default-track-flag", "3:1", "--default-track-flag", "4:1", tmp))
    shell(f"rm -rf {DEV} {OUT}; mkdir -p {DEV} {DEV}/rename {OUT}")
    for name in ("My.Show.S01E01.1080p.WEB-DL.x264.mkv", "defaults.mkv"):
        print(adb("push", src, f"{DEV}/{name}").strip()[-80:])
    for name in ("One.Movie.2021.1080p.BluRay.x264.mkv", "Two.Movie.2022.720p.WEBRip.x265.mkv"):
        adb("push", s, f"{DEV}/rename/{name}")
    return src


def ff(*a):
    r = subprocess.run(["ffmpeg", "-v", "error", "-y", *a], capture_output=True, text=True)
    if r.returncode:
        print("FFMPEG", r.stderr[-400:])
    return r.returncode == 0


def probe(path):
    out = sh("ffprobe", "-v", "error", "-show_entries", "stream=codec_type", "-of", "csv=p=0", path)
    kinds = [k for k in out.split() if k in ("video", "audio", "subtitle", "attachment")]
    dur = sh("ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", path).strip()
    vid = sh("ffprobe", "-v", "error", "-select_streams", "v:0", "-count_packets", "-show_entries",
             "stream=nb_read_packets", "-of", "csv=p=0", path).strip().strip(",")
    try:
        return kinds, float(dur), int(vid)
    except ValueError:
        return kinds, 0.0, 0


def sha(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for b in iter(lambda: f.read(1 << 20), b""):
            h.update(b)
    return h.hexdigest()


def files_on_device(path):
    return [x for x in shell(f"find {path} -type f 2>/dev/null").splitlines() if x.startswith("/")]


def wait_job(done, secs=180):
    """Waits until one of the texts in `done` shows. Returns that text, or None."""
    end, last = time.time() + secs, ""
    while time.time() < end:
        ns = nodes()
        for d in done:
            if find(d, ns, contains=True):
                return d
        now = " | ".join(texts(ns))[:200]
        if now != last:
            print("  progress:", now, flush=True)
            last = now
        time.sleep(1.5)
    return None


# ---- the walk -----------------------------------------------------------------

# What the pages of a finished split and merge say, in both designs
SPLIT_DONE, MERGE_DONE = "Split done", "Merge done"

STEPS = []


def step(f):
    STEPS.append(f)
    return f


@step
def first_run():
    start(clear=True)
    t = screen("01_tour_what_it_does")
    check("tour: opens on the first start, and can be skipped", "Welcome to Video Splitter" in t and "Skip" in t, str(t)[:200])
    check("tour: asks for a star on GitHub", "Like the app? Star it on GitHub" in t, str(t)[:400])
    tap("Next")
    screen("01_tour_how_jobs_run")
    tap("Next")
    t = screen("01_tour_how_it_looks", scrolls=2)
    check("tour: asks for design, colour, and light or dark", all(x in t for x in ("Classic", "Blocks", "Colour", "Light or dark")), str(t)[:300])
    tap("Choose where to save")
    t = screen("01_first_run")
    check("first run asks for a folder", "Pick folder" in t, "")
    tap("Pick folder")
    screen("02_folder_picker")
    pick_folder("AA_Out")
    if not PHONE:
        print("  folders", shell("ls -la /sdcard | head -30"))
    t = screen("03_library_empty")
    check("library opens after the folder is chosen", "New Split" in t, "")


@step
def settings_and_sub_screens():
    start()
    tap("Settings")
    t = screen("04_settings", scrolls=3)
    check("settings hides raw storage links", not any("content://" in x or "%3A" in x for x in t),
          "; ".join(x for x in t if "content://" in x or "%3A" in x)[:160])
    open_pages((("Cleanup rules", "05_cleanup_patterns"), ("Diagnostic logs", "06_logs"),
                ("Open source licences", "07_oss_notices"), ("How to use", "08_help"),
                ("Check for updates", "08_updates"), ("Rename videos", "09_rename_home")))
    start()
    tap("Settings")
    t = screen("09_settings_end", scrolls=6)
    check("settings: the developer and the other apps are at the end", all(x in t for x in ("worlon-code", "Zip splitter", "HTML Viewer", "PDF Manager")), str(t[-14:]))
    tap("worlon-code", scrolls=6)
    time.sleep(4)
    front = shell("dumpsys window | grep mCurrentFocus")
    check("settings: a tap on the developer leaves for the web page", PKG not in front, front.strip()[:200])
    crashed("developer")


def open_pages(pages, tag=""):
    """Every page behind Settings."""
    for label, name in pages:
        try:
            start()
            tap("Settings")
            tap(label, 3, scrolls=6)
            time.sleep(1.5)
            t = screen(name, scrolls=2)
            check(f"{tag}{label} opens", len(t) > 2, f"{len(t)} texts")
        except Exception as e:
            check(f"{tag}{label} opens", False, repr(e)[:300])
        crashed(name)


def app_log(lines):
    """The end of the app's own log, without stack frames and FFmpeg's track listing, and the video
    library's own messages."""
    out = shell(f"run-as {PKG} sh -c 'cat cache/logs/* 2>/dev/null' | tail -n 900")
    skip = re.compile(r"^\s+at |stderr\s*$|\(copy\)|Metadata:|Stream #|^\s+(BPS|DURATION|NUMBER_OF|_STAT|ENCODER)|configuration:|  lib(av|sw)")
    kept = [x for x in out.splitlines() if x.strip() and not skip.search(x)]
    print("  APPLOG " + "\n  APPLOG ".join(x[:400] for x in kept[-lines:]))
    out = shell("logcat -d -v brief ffmpeg-kit:V AndroidRuntime:E System.err:W '*:S' | tail -n 60")
    print("  LOGCAT " + "\n  LOGCAT ".join(x[:300] for x in out.splitlines() if not skip.search(x)))


def review_split(name=None):
    """From the split page to its last look at all of the choices."""
    wait("How to split", 25)
    tap("Start split", contains=True, scrolls=4)
    ok = wait("Ready to split", 10) is not None
    t = screen(name) if name else texts()
    check("split: the last look has every choice", ok and all(any(w == x or w in x for x in t) for w in ("Name", "How", "Result", "Each part", "Save to")), str(t)[:400])


def split_job(tag, byte=False, leave_out=None):
    start()
    tap("New Split")
    screen(f"{tag}_1_picker")
    pick_file("AA_In", "My.Show.S01E01.1080p.WEB-DL.x264.mkv")
    time.sleep(3)
    t = screen(f"{tag}_2_after_pick", scrolls=1)
    check(f"{tag}: the split page opens with the video", "How to split" in t and any(" audio" in x for x in t), str(t)[:300])
    check(f"{tag}: config hides raw storage links", not any("content://" in x for x in t),
          "; ".join(x for x in t if "content://" in x)[:160])
    if leave_out:
        tap("Audio and subtitles", contains=True, scrolls=3)
        t = screen(f"{tag}_3a_tracks", scrolls=2)
        tap(leave_out, contains=True, scrolls=2)
        tap("Done", scrolls=2)
        t = screen(f"{tag}_3b_left_out")
        check(f"{tag}: says what is kept", any("Kept:" in x for x in t), str(t)[:200])
    if byte:
        for _ in range(3):
            scroll(False)
        tap("Exact byte copy", contains=True)
        check(f"{tag}: says that the parts will not play", any("will not play on their own" in x for x in texts()), str(texts())[:300])
        tap("By size")
        # The sample is about 2 MB, so 1 MB a part gives several parts
        tap("MB")
        field = next((n for n in nodes() if n.cls == "EditText"), None)
        if field:
            tap_node(field)
            shell("input keyevent 123" + " 67" * 8)
            shell("input text 1")
            time.sleep(0.5)
            if "mInputShown=true" in shell("dumpsys input_method"):
                back()
            time.sleep(1)
        screen(f"{tag}_3b_config_byte", scrolls=1)
    review_split(f"{tag}_4_confirm")
    tap("Start")
    end = wait_job([SPLIT_DONE, "failed", "Error", "couldn't"], 150)
    screen(f"{tag}_5_result", scrolls=1)
    if end != SPLIT_DONE:
        app_log(70)
    check(f"{tag}: job finishes", end == SPLIT_DONE, str(end))
    crashed(tag)
    return end == SPLIT_DONE


def pull_all(sub):
    d = os.path.join(WORK, sub)
    os.makedirs(d, exist_ok=True)
    got = []
    for p in files_on_device(OUT):
        dst = os.path.join(d, p[len(OUT) + 1:].replace("/", "__"))
        pull(p, dst)
        got.append((p, dst))
    for p, dst in got:
        print("  file", p, os.path.getsize(dst) if os.path.exists(dst) else "missing")
    return got


def choose_files_app():
    """With more than one files app, the phone asks which one to use. Android's own one is taken, once."""
    asked = resumed()
    if "documentsui" in asked.lower() or any("part001" in x for x in texts()):
        return
    print("  Open folder led to", asked, "- the apps for it:",
          *sorted(set(re.findall(r"packageName=(\S+)", shell(
              "cmd package query-activities -a android.intent.action.VIEW -t vnd.android.document/directory")))))
    n = find("Files")
    if n:
        tap_node(n)
        time.sleep(1.5)
    n = find("Just once")
    if n:
        tap_node(n)
        time.sleep(1.5)
    print("  after the choice:", resumed())


def resumed():
    """The page in front, by the name that Android gives it."""
    m = re.search(r" u\d+ (\S+)", shell("dumpsys activity activities | grep -m1 -i resumedactivity"))
    return m[1] if m else ""


@step
def split_structural():
    if split_job("10_split"):
        n = find("Share")
        if n:
            tap_node(n)
            time.sleep(1.5)
            t = texts()
            check("split result: Share opens something", "Split done" not in t, "")
            if "Split done" not in t:
                back()
        if find("Open folder"):
            left = tap_away("Open folder", "Split done")
            choose_files_app()
            for _ in range(20):  # the files app can take a while to list the files
                if any("part001" in x for x in texts()):
                    break
                time.sleep(1)
            t = screen("10_split_5b_open_folder")
            check("split result: Open folder shows the parts' folder", left and any("part001" in x for x in t), str(t)[:300])
            for _ in range(4):
                if "Split done" in texts():
                    break
                back()
        try:
            tap("Merge back", 5, scrolls=2)
            time.sleep(6)
            t = screen("10_split_6_merge_back", scrolls=1)
            listed = {x for x in t if re.search(r"part\d+", x)}
            check("split result: Merge back lists the parts", len(listed) > 1, str(sorted(listed))[:200])
        except LookupError as e:
            check("split result: Merge back lists the parts", False, str(e)[:200])
    src = probe(f"{WORK}/src.mkv")
    parts = [d for p, d in pull_all("split") if ".mkv" in p]
    got = [probe(p) for p in sorted(parts)]
    print("  source", src, "parts", got)
    if got:
        extra = sum(g[2] for g in got) - src[2]
        check("split: parts hold every frame once", abs(extra) <= 3 * len(got), f"{extra} frames more than the source")
        check("split: parts keep every track", all(g[0] == src[0] for g in got), str([len(g[0]) for g in got]))


def merge_job(tag, names, folder):
    start()
    tap("New Merge")
    time.sleep(1)
    screen(f"{tag}_1_order_empty")
    tap("Add parts")
    picker_root("AA_Out")
    picker_open("AA_Out")
    for f in folder:
        picker_open(f)
    first = True
    for name in names:
        n = in_list(name)
        if not n:
            scroll()
            n = in_list(name, 1)
        if not n:
            raise LookupError(f"'{name}' is not in the picker; it shows {texts()[:40]}")
        x, y = n.xy
        shell(f"input swipe {x} {y} {x} {y} 900" if first else f"input tap {x} {y}")
        first = False
        time.sleep(0.8)
    tap("Open", 5) if find("Open") else tap("Select", 5)
    time.sleep(5)
    screen(f"{tag}_2_order", scrolls=1)
    tap("Next", scrolls=2)
    time.sleep(1)
    t = screen(f"{tag}_3_config")
    check(f"{tag}: config hides raw storage links", not any("content://" in x for x in t),
          "; ".join(x for x in t if "content://" in x)[:160])
    # Classic says "Start merge", and Blocks says how many parts it joins
    tap(next((x for x in t if re.fullmatch(r"Join \d+ parts", x)), "Start merge"), scrolls=2)
    end = wait_job([MERGE_DONE, "failed", "Error", "couldn't"], 150)
    screen(f"{tag}_4_result", scrolls=1)
    if end != MERGE_DONE:
        app_log(70)
    check(f"{tag}: job finishes", end == MERGE_DONE, str(end))
    crashed(tag)
    return end


def merge_result_on_a_short_screen():
    """On a short screen, such as a phone held sideways, the details and the last button need scrolling."""
    global SIZE
    shell("wm size 1080x900")
    SIZE = (1080, 900)
    time.sleep(3)
    seen = set()
    for _ in range(6):
        seen.update(texts())
        scroll()
    seen.update(texts())
    screen("21_merge_result_short_screen")
    check("merge result: a short screen shows the details and the buttons",
          {"Container", "Time taken", "Share", "Play"} <= seen, str(sorted(seen)))
    phone()
    time.sleep(1)


@step
def merge_structural():
    parts = [p for p in files_on_device(OUT) if re.search(r"part\d+.*\.mkv$", p)]
    lists = [p for p in files_on_device(OUT) if p.endswith(".split.json")]
    check("split: the list of parts is in the parts' folder",
          bool(lists) and all(os.path.dirname(p) in {os.path.dirname(x) for x in parts} for p in lists), str(lists))
    parts.sort()
    if len(parts) < 2 and not PHONE:
        print("  the app made no parts here, so the merge uses parts cut on the computer")
        shell(f"mkdir -p {OUT}/made")
        ff("-i", f"{WORK}/src.mkv", "-map", "0", "-c", "copy", "-f", "segment", "-segment_time", "15",
           "-segment_format", "matroska", "-reset_timestamps", "1", f"{WORK}/made_part%02d.mkv")
        for f in sorted(os.listdir(WORK)):
            if f.startswith("made_part"):
                adb("push", f"{WORK}/{f}", f"{OUT}/made/{f}")
        parts = sorted(p for p in files_on_device(OUT) if "/made_part" in p)
    if not check("merge: has parts to merge", len(parts) > 1, str(len(parts))):
        return
    before = set(files_on_device(OUT))
    rel = parts[0][len(OUT) + 1:].split("/")
    merge_job("20_merge", [os.path.basename(p) for p in parts], rel[:-1])
    if not PHONE:
        merge_result_on_a_short_screen()
    if find("Play"):
        tap("Play")
        time.sleep(2)
        check("merge result: Play Video opens something", "Merge done" not in texts(), "")
        start()
    new = [p for p in files_on_device(OUT) if p not in before and p.endswith(".mkv")]
    print("  new files", new)
    if not check("merge: output file exists", bool(new), str(new)):
        return
    dst = f"{WORK}/merged.mkv"
    pull(new[0], dst)
    s, m = probe(f"{WORK}/src.mkv"), probe(dst)
    print("  source", s, "merged", m)
    check("merge: every track is kept", s[0] == m[0], f"source {s[0]} merged {m[0]}")
    check("merge: frame count matches", abs(m[2] - s[2]) <= 9, f"source {s[2]} merged {m[2]}")
    check("merge: length matches", abs(m[1] - s[1]) < 1.5, f"source {s[1]:.2f}s merged {m[1]:.2f}s")


@step
def byte_split_and_merge():
    shell(f"rm -rf {OUT}/*")
    split_job("30_byte_split", byte=True)
    parts = sorted(p for p in files_on_device(OUT) if "part_" in p)
    pull_all("byte")
    if not check("byte split: parts written", len(parts) > 1, str([os.path.basename(p) for p in parts])):
        return
    before = set(files_on_device(OUT))
    merge_job("31_byte_merge", [os.path.basename(p) for p in parts], parts[0][len(OUT) + 1:].split("/")[:-1])
    new = [p for p in files_on_device(OUT) if p not in before]
    print("  new files", new)
    if new:
        dst = f"{WORK}/bytemerged.mkv"
        pull(new[0], dst)
        check("byte merge: identical to the source", sha(dst) == sha(f"{WORK}/src.mkv"), os.path.basename(new[0]))
    else:
        check("byte merge: output file exists", False, "")


@step
def default_tracks():
    set_default_tracks("defaults.mkv", f"{WORK}/src.mkv", "40_defaults")


@step
def default_tracks_without_room():
    """A file that FFmpeg wrote, such as every part and merge of this app, has no spare room."""
    adb("push", f"{WORK}/tmp.mkv", f"{DEV}/no_room.mkv")
    set_default_tracks("no_room.mkv", f"{WORK}/tmp.mkv", "46_no_room")
    shell(f"rm -f {DEV}/no_room.mkv")


def default_rows(path):
    """Kind, default flag and language of each track."""
    return sh("ffprobe", "-v", "error", "-show_entries", "stream=codec_type:stream_tags=language:stream_disposition=default",
              "-of", "csv=p=0", path).split()


def set_default_tracks(name, src, tag):
    """Makes the English audio the default one."""
    start()
    tap("Default tracks", contains=True)
    time.sleep(1)
    screen(f"{tag}_1_home")
    tap("Pick a file")
    pick_file("AA_In", name)
    time.sleep(3)
    screen(f"{tag}_2_list")
    tap(name, contains=True)
    time.sleep(1)
    screen(f"{tag}_3_editor", scrolls=1)
    ns = nodes()
    eng = [n for n in ns if n.text.startswith("English")]
    print("  english rows", [(n.text, n.b) for n in eng])
    if eng:
        tap_node(eng[0])
    n = find("Save choice") or find("Save")  # the Blocks design has the short word
    if n:
        tap_node(n)
    t = screen(f"{tag}_4_ready", scrolls=1)
    lab = next((x for x in t if x.lower().startswith("apply") and "similar" not in x.lower()), None)
    if lab:
        tap(lab)
        time.sleep(3)
        n = find("Apply") or find("Confirm") or find("Continue")
        if n:
            screen(f"{tag}_5_confirm")
            tap_node(n)
        wait("Done", 40)
    screen(f"{tag}_6_result", scrolls=1)
    dst = f"{WORK}/after_{name}"
    pull(f"{DEV}/{name}", dst)
    s, m = probe(src), probe(dst)
    changed = sha(dst) != sha(src)
    print(sh("mkvmerge", "-i", dst))
    rows = default_rows(dst)
    print("  default flags after:", rows)
    check(f"{name}: the change is written", changed and "audio,1,eng" in rows and "audio,0,jpn" in rows, str(rows))
    check(f"{name}: same size, and the video still opens",
          s == m and os.path.getsize(src) == os.path.getsize(dst), f"changed={changed} source {s} after {m}")
    crashed(name)


@step
def rename_videos():
    for turn in (1, 2):
        if turn == 1:
            start()
            tap("Settings")
            tap("Rename videos", 3, scrolls=6)
            time.sleep(1)
        t = screen(f"50_rename_{turn}_home", scrolls=1)
        tap("Pick a folder")
        picker_root("AA_In")
        picker_open("AA_In", "rename")
        n = wait("USE THIS FOLDER", 6, contains=True)
        tap_node(n)
        n = wait("ALLOW", 5)
        if n:
            tap_node(n)
        time.sleep(3)
        t = screen(f"51_rename_{turn}_preview", scrolls=2)
        if turn == 1:
            check("rename: the file list and its buttons are on the screen",
                  any(re.fullmatch(r"Rename \d+", x) for x in t), "")
        if turn == 1:
            lab = next((x for x in t if re.fullmatch(r"Rename \d+", x)), None)
            if lab:
                tap(lab, scrolls=3, last=True)
                time.sleep(3)
            screen("52_rename_results", scrolls=1)
            print("  names now", files_on_device(f"{DEV}/rename"))
            done = files_on_device(f"{DEV}/rename")
            check("rename: the files get their clean names",
                  len(done) == 2 and not any("1080p" in x or "720p" in x for x in done), str(done))
            adb("push", f"{WORK}/s.srt", f"{DEV}/rename/Six.Movie.2026.1080p.BluRay.x264.mkv")
            tap("Done")
            time.sleep(1)
        else:
            check("rename: a second folder in one visit is cleaned too",
                  "Six Movie (2026).mkv" in t and "Rename 1" in t, "")
    crashed("rename")


@step
def library_with_jobs():
    start()
    screen("60_library_jobs", scrolls=1)


@step
def failed_job_and_retry():
    """The source file disappears before the job starts, then comes back for a Retry."""
    f = f"{DEV}/gone.mkv"
    shell(f"cp {DEV}/defaults.mkv {f}")
    start()
    tap("New Split")
    pick_file("AA_In", "gone.mkv")
    time.sleep(3)
    review_split()
    shell(f"mv {f} {f}.bak")
    tap("Start")
    end = wait_job([SPLIT_DONE, "failed", "Error"], 60)
    screen("61_failed_progress")
    check("failed job: says that it failed", end in ("failed", "Error"), str(end))
    start()
    ns = nodes()
    row = find("gone", ns, contains=True) or find("Failed", ns, contains=True)
    if not check("failed job: is in the library", bool(row), str(texts(ns))[:300]):
        return
    tap_node(row)
    t = screen("62_failed_details")
    if not check("failed job: tapping it opens the details", "Show technical details" in t, ""):
        return
    shell(f"mv {f}.bak {f}")
    before = set(files_on_device(OUT))
    tap("Retry", scrolls=1)
    time.sleep(20)
    screen("63_after_retry")
    check("failed job: Retry makes the parts", len(set(files_on_device(OUT)) - before) > 1, "")
    crashed("failed_job")


@step
def split_a_long_name():
    """A title that uses all of the 255 bytes a file name can have. Telugu takes three for a letter."""
    title = "దేవర " * 20
    while len((title + ".mkv").encode()) > 255:
        title = title[:-1]
    title = title.strip()
    new_copy(f"'{title}.mkv'")
    start()
    before = set(files_on_device(OUT))
    queue_split(f"{title}.mkv")
    end = wait_job([SPLIT_DONE, "failed", "Error"], 90)
    screen("64_long_name")
    parts = [p for p in set(files_on_device(OUT)) - before if p.endswith(".mkv")]
    check("long name: the split makes its parts", end == SPLIT_DONE and len(parts) > 1, f"{end} {len(parts)}")
    check("long name: the parts keep the title", bool(parts) and all("దేవర" in p for p in parts), str(parts)[:300])
    crashed("long_name")


def queue_split(name):
    """Starts a split from the library and leaves the app on the job's page. The app stays open, so
    the jobs before this one go on."""
    tap("New Split")
    pick_file("AA_In", name)
    review_split()
    tap("Start")


def start_smooth(name):
    """Starts Smooth seeking for a video, from Home and back to it."""
    tap("Smooth seeking")
    tap("Add videos")
    picker_root("AA_In")
    picker_open("AA_In")
    pick_in_list([name])
    wait("Start 1 video", 60)
    tap("Start 1 video")
    if find("Before you start"):
        tap("Start anyway")
    wait("Recent", 15)


def job_status(name):
    """The status that the library shows for the newest job of this name."""
    ns = nodes()
    row = find(name, ns, contains=True)
    states = {"Waiting": "QUEUED", "Done": "DONE", "Failed": "FAILED", "Cancelled": "CANCELLED"}

    def state(n):
        return "RUNNING" if re.fullmatch(r"\d+%", n.text or "") else states.get(n.text)

    hit = [n for n in ns if row and state(n) and row.b[1] - 60 <= n.xy[1] <= row.b[3] + 120]
    return state(hit[0]) if hit else None


def percent_of(name):
    """The percent that the list shows next to a running job."""
    ns = nodes()
    row = find(name, ns, contains=True)
    hit = [n for n in ns if row and re.fullmatch(r"\d+%", n.text or "") and row.b[1] - 60 <= n.xy[1] <= row.b[3] + 120]
    return int(hit[0].text[:-1]) if hit else None


def to_library():
    """From a job's page, or from the result that it turns into when the job is done."""
    for _ in range(5):
        n = find("Close")
        if not n:
            return
        tap_node(n)


def open_job(name):
    """Opens the page of a job from a list. On a tablet the tap shows the job beside the list, with a button for its page."""
    tap(name, contains=True)
    n = wait("Open progress", 2) or find("Open result")
    if n:
        tap_node(n)


def wait_status(name, wanted, secs):
    end, now = time.time() + secs, None
    while time.time() < end:
        now = job_status(name)
        if now in wanted:
            return now
        time.sleep(1)
    return now


def parts_of(name):
    return sorted(p for p in files_on_device(OUT) if os.path.basename(p).startswith(name) and p.endswith(".mkv"))


def new_copy(name, folder=DEV):
    """The short sample under a name of its own, so that its job and its parts can be told apart."""
    shell(f"cp {DEV}/defaults.mkv {folder}/{name}")


def push_long_video(name="long", hours=5, crf=23):
    """Hours of tiny pictures. Reading its key pictures and splitting it both take a while."""
    if f"{DEV}/{name}.mkv" in files_on_device(DEV):
        return
    t0 = time.time()
    ten, src = os.path.join(WORK, f"ten_{name}.mkv"), os.path.join(WORK, f"{name}.mkv")
    ff("-f", "lavfi", "-i", "testsrc2=s=128x72:r=24:d=600", "-f", "lavfi", "-i", "sine=440:d=600",
       "-c:v", "libx264", "-preset", "ultrafast", "-crf", str(crf), "-g", "48", "-c:a", "aac", "-b:a", "32k", ten)
    ff("-stream_loop", str(hours * 6 - 1), "-i", ten, "-map", "0", "-c", "copy", src)
    print(adb("push", src, f"{DEV}/{name}.mkv", timeout=300).strip()[-100:])
    print(f"  {name} video ready after {time.time() - t0:.0f}s, {os.path.getsize(src) >> 20} MB,",
          shell("df -h /sdcard | tail -1").strip())


@step
def cancel_jobs():
    """Cancels a waiting job, a running one with another behind it, and one that is still being read."""
    push_long_video("endless", hours=20, crf=32)  # must outlast the picking of two more videos
    for name in ("waits.mkv", "follows.mkv"):
        new_copy(name)
    start()
    queue_split("endless.mkv")
    wait("Cancel job", 10)
    tap("Close")
    queue_split("waits.mkv")
    t = screen("80_waiting_job")
    first_runs = any("in line" in x for x in t)
    check("cancel: the second job waits for the first", first_runs, str(t)[:200])
    tap("Remove from queue")
    wait("Recent", 10)
    got = wait_status("waits", ("CANCELLED",), 15)
    screen("81_waiting_job_cancelled")
    check("cancel: a waiting job can be cancelled", got == "CANCELLED", str(got))
    check("cancel: the job in front of it goes on", job_status("endless") == "RUNNING", str(job_status("endless")))

    queue_split("follows.mkv")
    wait("Remove from queue", 10)
    tap("Close")
    open_job("endless")
    wait("Cancel job", 10)
    screen("82_running_job")
    tap("Cancel job")
    wait("Recent", 15)
    got = wait_status("endless", ("CANCELLED",), 20)
    check("cancel: a running job can be cancelled", got == "CANCELLED", str(got))
    got = wait_status("follows", ("DONE", "FAILED", "CANCELLED"), 90)
    screen("83_job_after_a_cancelled_one")
    check("cancel: the job after a cancelled one still runs to its end", got == "DONE", str(got))
    frames = 0
    for p in parts_of("follows"):
        dst = os.path.join(WORK, os.path.basename(p))
        pull(p, dst)
        frames += probe(dst)[2]
    want = probe(f"{WORK}/src.mkv")[2]
    check("cancel: that job has all of its video", 0 <= frames - want <= 9, f"{frames} frames, source {want}")
    # Finished parts stay, for the user or for a later Resume. A half-written one must not
    left = [int(x) for x in shell(f"find {OUT} -name 'endless.part*.mkv' -exec stat -c %s {{}} ';'").split()]
    whole = os.path.getsize(f"{WORK}/endless.mkv") / 3 * .95
    check("cancel: only finished parts are left of the cancelled jobs",
          not parts_of("waits") and len(left) < 3 and all(x > whole for x in left), f"{left}, a part is about {whole / .95:.0f}")
    crashed("cancel_jobs")
    shell(f"rm -f {DEV}/endless.mkv")


@step
def cancel_while_reading():
    push_long_video("endless", hours=20, crf=32)  # must still be read when the screen is looked at
    start()
    queue_split("endless.mkv")
    n = wait("Cancel job", 10)
    t = texts()
    reading = "Finding where to cut…" in t
    check("cancel while reading: the app is reading the video", reading, str(t)[:200])
    t0 = time.time()
    tap_node(n)
    gone = wait("Recent", 15)
    got = wait_status("endless", ("CANCELLED",), 15)
    check("cancel while reading: the job stops within 10 seconds",
          bool(gone) and got == "CANCELLED" and time.time() - t0 < 10, f"{got} after {time.time() - t0:.1f}s")
    # A job that only looks cancelled would hold this one up
    new_copy("next.mkv")
    queue_split("next.mkv")
    end = wait_job([SPLIT_DONE, "failed", "Error"], 60)
    check("cancel while reading: the next job runs", end == SPLIT_DONE, str(end))
    crashed("cancel_while_reading")


def hold(label):
    """Presses and holds what has [label] in its name."""
    n = wait(label, 10, contains=True)
    if not n:
        raise LookupError(f"'{label}' is not on the screen; it shows {texts()[:40]}")
    shell(f"input swipe {n.xy[0]} {n.xy[1]} {n.xy[0]} {n.xy[1]} 900")
    time.sleep(1)


@step
def several_jobs_at_once():
    """Cancels one running and two waiting jobs together, then deletes the three together."""
    names = ("batch0", "batch1", "batch2")  # no other job has these names
    if PHONE:  # splits hours of video before the next one can be picked, so it gets a harder job
        adb("push", f"{WORK}/busy.mkv", f"{DEV}/batch0.mkv", timeout=600)
    else:
        push_long_video("endless", hours=20, crf=32)
        shell(f"mv {DEV}/endless.mkv {DEV}/batch0.mkv")
    for name in names[1:]:
        new_copy(f"{name}.mkv")
    start()
    for name in names:
        if PHONE and name == "batch0":
            start_smooth(f"{name}.mkv")
            continue
        queue_split(f"{name}.mkv")
        wait("Cancel job" if name == "batch0" else "Remove from queue", 10)
        tap("Close")
    tap("Jobs")
    if PHONE:
        first = last = percent_of("batch0")
        end = time.time() + 90
        while first is not None and last == first and time.time() < end:
            time.sleep(3)
            last = percent_of("batch0")
        check("several jobs: the percent goes on after two more videos were picked",
              first is not None and last is not None and last > first, f"{first}% then {last}%")
    hold("batch2")
    for name in ("batch1", "batch0"):
        tap(name, contains=True)
    screen("84_jobs_selected")
    check("several jobs: a long press and two taps select three", find("3 selected") is not None, str(texts())[:300])
    tap("Cancel 3 jobs")
    screen("85_cancel_several")
    tap("Keep")
    check("several jobs: Keep leaves them all as they are",
          tuple(job_status(name) for name in names) == ("RUNNING", "QUEUED", "QUEUED"), str(texts())[:300])
    tap("Cancel 3 jobs")
    tap("Cancel jobs")
    got = [wait_status(name, ("CANCELLED", "DONE", "FAILED"), 20) for name in names]
    screen("86_several_cancelled")
    if "FAILED" in got:  # tells why, for example that the phone's encoder stopped answering
        tap(names[got.index("FAILED")], contains=True)
        screen("86_why_it_failed")
        got.append(str(texts())[:300])
        tap("Close") if find("Close") else back()
    check("several jobs: all three are cancelled, and none of them ran in between",
          got == ["CANCELLED"] * 3 and not parts_of("batch1") and not parts_of("batch2"), str(got))

    files = set(files_on_device(OUT)) | set(files_on_device(DEV))
    tap("More")
    tap("Select jobs")
    for name in names:
        tap(name, contains=True)
    tap("Delete 3 jobs")
    screen("87_delete_several")
    tap("Delete")
    time.sleep(1)
    screen("88_several_deleted")
    check("several jobs: all three are off the list, and other jobs stay",
          not any(find(name, contains=True) for name in names) and find("No jobs yet.") is None, str(texts())[:300])
    after = set(files_on_device(OUT)) | set(files_on_device(DEV))
    check("several jobs: every video and finished part is still there", after == files, str(files ^ after)[:300])

    start()
    queue_split("batch1.mkv")
    end = wait_job([SPLIT_DONE, "failed", "Error"], 60)
    check("several jobs: a new job runs after that", end == SPLIT_DONE, str(end))
    crashed("several_jobs_at_once")
    shell(f"rm -f {DEV}/batch0.mkv {DEV}/batch1.mkv {DEV}/batch2.mkv")


@step
def open_from_another_app():
    """Another app hands over a video, once with this app closed and once with it open."""
    shell("content call --uri content://media --method scan_volume --arg external_primary")
    time.sleep(3)
    rows = shell("content query --uri content://media/external/video/media --projection _id:_display_name")
    hit = re.search(r"_id=(\d+), _display_name=defaults\.mkv", rows)
    if not hit:
        if not PHONE:
            print("  MediaStore", rows[:600])
        raise LookupError("Android's list of videos doesn't have defaults.mkv")
    view = (f"am start -W -a android.intent.action.VIEW -t video/x-matroska --grant-read-uri-permission "
            f"-d content://media/external/video/media/{hit.group(1)} -n {PKG}/{ACT}")
    for name, prepare in (("closed", lambda: shell(f"am force-stop {PKG}")), ("open", start)):
        prepare()
        print("  view:", shell(view).replace("\n", " / ")[:300])
        n = wait("How to split", 25)
        t = screen(f"84_opened_while_{name}")
        check(f"open from another app: its video shows, with this app {name}",
              bool(n) and any("defaults" in x for x in t), str(t)[:300])
    crashed("open_from_another_app")


@step
def lock_the_screen():
    """A long split goes on with the screen off."""
    push_long_video()
    shell(f"rm -rf {OUT}/*")
    start()
    queue_split("long.mkv")
    wait("Cancel job", 10)
    shell("input keyevent 223")
    time.sleep(20)
    print("  screen", shell("dumpsys power | grep mWakefulness=").strip(), "parts", len(parts_of("long")))
    shell("input keyevent 224; wm dismiss-keyguard; input keyevent 82")
    time.sleep(2)
    end = wait_job([SPLIT_DONE, "failed", "Error"], 240)
    screen("85_after_the_lock")
    check("screen off: a long split finishes", end == SPLIT_DONE and len(parts_of("long")) > 1,
          f"{end}, {len(parts_of('long'))} parts")
    crashed("lock_the_screen")
    shell(f"rm -rf {OUT}/*")


@step
def resume_after_the_app_is_killed():
    """The app dies in the middle of a long split. Resume keeps the finished parts."""
    push_long_video()
    shell(f"rm -rf {OUT}/*")
    start()
    queue_split("long.mkv")
    label = wait_job(["Part 2 of", "Part 3 of", SPLIT_DONE, "failed"], 240)
    shell(f"am force-stop {PKG}")
    if not check("resume: the app is killed half-way", str(label).startswith("Part"), str(label)):
        return
    stat = f"find {OUT} -name '*.mkv' -exec stat -c '%n %s %Y' {{}} ';'"
    killed_at = int(shell("date +%s").strip())
    print("  left after the kill:", shell(stat).replace("\n", " | "))
    start()
    got = job_status("long")
    tap("long", contains=True)
    time.sleep(1)
    t = screen("88_job_to_resume")
    check("resume: the job offers it and counts the finished parts", got == "FAILED" and "Resume" in t and
          any("parts are finished" in x or "part is finished" in x or "is finished" in x for x in t), f"{got} {str(t)[:300]}")
    low = find("Resume")
    check("resume: its button is above the phone's own bar", low and low.b[3] <= SIZE[1] - 126, f"{low and low.b} of {SIZE}")
    tap("Resume")
    end = wait_job([SPLIT_DONE, "failed"], 240) if find("Cancel job") or wait("Cancel job", 5) else None
    if not end:  # the list stays on the screen: follow the job there
        end = {"DONE": SPLIT_DONE}.get(wait_status("long", ("DONE", "FAILED"), 240))
    screen("89_resumed")
    lines = [x.rsplit(" ", 2) for x in shell(stat).splitlines() if x.startswith("/")]
    print("  after Resume:", lines)
    check("resume: the split finishes", end == SPLIT_DONE and len(lines) == 3, f"{end}, {len(lines)} parts")
    kept = [x[0] for x in lines if int(x[2]) <= killed_at]
    check("resume: the finished parts are not made again", 0 < len(kept) < len(lines), str(kept))
    frames = 0
    for path, _, _ in lines:
        dst = os.path.join(WORK, "resumed_" + os.path.basename(path))
        pull(path, dst)
        frames += probe(dst)[2]
    want = probe(f"{WORK}/long.mkv")[2]
    check("resume: together the parts have the whole video", 0 <= frames - want <= 9, f"{frames} pictures, source {want}")
    crashed("resume")
    shell(f"rm -rf {OUT}/*")


@step
def background_time_limit():
    """Android 15 ends background work after 6 hours in a day. Here it gets 8 seconds."""
    if int(shell("getprop ro.build.version.sdk").strip() or 0) < 35:
        print("  this Android has no such limit")
        return
    push_long_video("endless", hours=20, crf=32)  # must still be at work when the limit comes
    new_copy("later.mkv")
    shell(f"am force-stop {PKG}; rm -rf {OUT}/*")
    # Google's services set Android's settings back to their own values now and then
    shell("device_config set_sync_disabled_for_tests persistent")
    adb("logcat", "-c")
    try:
        ours = re.compile(rf"time limit reached|timed? ?out.*{re.escape(PKG)}|{re.escape(PKG)}.*timed? ?out|DidNotStop", re.I)
        start()
        for _ in range(3):
            shell("device_config put activity_manager data_sync_fgs_timeout_duration 8000")
            queue_split("endless.mkv")
            wait("Cancel job", 10)
            tap("Close")
            queue_split("later.mkv")
            wait("Remove from queue", 10)
            to_library()
            if job_status("endless") == "RUNNING":
                break
            # The app is in the background while the file picker is open, so the limit can come there too
            if ours.search(adb("logcat", "-d", "-v", "brief")):
                break
            # On a fast machine the long job can be over before the second video is picked
            print("  the long job was already over, so both are started again")
            wait_status("later", ("DONE", "FAILED"), 90)
            shell(f"rm -rf {OUT}/*")
        # The limit counts while the app is in the background. A slow emulator can miss the home key
        for _ in range(6):
            shell("input keyevent 3")
            time.sleep(10)
            log = adb("logcat", "-d", "-v", "brief")
            if ours.search(log):
                break
        else:
            print("  limit:", shell("device_config get activity_manager data_sync_fgs_timeout_duration").strip())
            print("  in front:", shell("dumpsys activity activities | grep -i ResumedActivity").strip()[:300])
            print("  service:", " ".join(shell(f"dumpsys activity services {PKG} | grep -iE 'foreground|fgs|timeout'").split())[:600])
        for x in [x for x in log.splitlines() if ours.search(x)][:12]:
            print("  LOG", x[:240])
        crashed("background_time_limit")
        check("time limit: Android ended the work", bool(ours.search(log)), "")
        check("time limit: the app is still alive", bool(shell(f"pidof {PKG}").strip()), "")
    finally:
        shell("device_config delete activity_manager data_sync_fgs_timeout_duration")
        shell("device_config set_sync_disabled_for_tests none")
    shell(f"am start -W -n {PKG}/{ACT}")
    time.sleep(2)
    to_library()
    got = wait_status("later", ("DONE", "FAILED"), 90)
    screen("86_after_the_time_limit")
    check("time limit: the waiting job runs once the app is open again", got == "DONE", str(got))
    got = job_status("endless")
    check("time limit: the stopped job is marked as failed", got == "FAILED", str(got))
    tap("endless", contains=True)
    time.sleep(1)
    t = screen("87_time_limit_message")
    check("time limit: the job says why it stopped", any("6 hours of background work" in x for x in t), str(t)[:300])
    crashed("background_time_limit")
    shell(f"rm -f {DEV}/endless.mkv")


@step
def smooth_trial():
    """Runs the smooth seeking trial, which only the test build of its own branch has."""
    if "SmoothTrialActivity" not in shell(f"dumpsys package {PKG}"):
        print("  not in this build")
        return
    adb("logcat", "-c")
    shell(f"am start -n {PKG}/com.splitandmerge.mkvslice.smooth.SmoothTrialActivity --ez small true")
    lines, t0 = [], time.time()
    while time.time() - t0 < 900:
        time.sleep(5)
        lines = [l.split(": ", 1)[-1] for l in shell("logcat -d -v brief -s SMOOTH:I").splitlines() if "SMOOTH" in l]
        if any(l.startswith(("FINISHED", "STOPPED")) for l in lines):
            break
    print("\n".join("  | " + l for l in lines))
    shot("76_smooth_trial")
    gaps = [float(m[1]) for l in lines if "real time" in l for m in [re.search(r"longest gap ([0-9.]+)", l)] if m]
    check("smooth trial: finishes", any(l.startswith("FINISHED") for l in lines), f"{time.time() - t0:.0f}s")
    check("smooth trial: a keyframe every second", bool(gaps) and max(gaps) <= 1.1, str(gaps))
    crashed("smooth_trial")


@step
def split_without_subtitles():
    """Leaves the subtitle track out. The other tracks stay."""
    before = set(files_on_device(OUT))
    if not split_job("64_tracks", leave_out="Subtitle, "):
        return
    src = probe(f"{WORK}/src.mkv")
    for p in sorted(set(files_on_device(OUT)) - before):
        if p.endswith(".mkv"):
            dst = os.path.join(WORK, "tracks_" + os.path.basename(p))
            pull(p, dst)
            got = probe(dst)
            check("tracks: only the subtitle that was left out is missing",
                  sorted(got[0] + ["subtitle"]) == sorted(src[0]), f"{got[0]}, source {src[0]}")


@step
def split_several():
    """Picks two videos at once. Each one is split by a job of its own."""
    before = set(files_on_device(OUT))
    start()
    tap("New Split")
    pick_files("AA_In", ["My.Show.S01E01.1080p.WEB-DL.x264.mkv", "defaults.mkv"])
    time.sleep(3)
    t = screen("65_several_1", scrolls=3)
    if not check("several videos: one screen for all of them", "Same for all" in t, str(t)[:300]):
        return
    check("several videos: the button counts them", "Split 2 videos" in t, str(t)[-300:])
    tap("Split 2 videos")
    time.sleep(3)
    t = screen("66_several_queue")
    check("several videos: the library shows the queue", "Video Splitter" in t, str(t)[:200])
    folders = {}
    for _ in range(30):
        folders = {}
        for p in set(files_on_device(OUT)) - before:
            if p.endswith(".mkv"):
                folders.setdefault(os.path.dirname(p), []).append(os.path.basename(p))
        t = texts()
        if len(folders) == 2 and not any(re.search(r"running|queued|waiting|pending", x, re.I) for x in t):
            break
        time.sleep(4)
    screen("67_several_done")
    check("several videos: each one has its parts in its own folder",
          len(folders) == 2 and all(len(x) > 1 for x in folders.values()), str(folders)[:400])
    crashed("split_several")


def longest_gap(path):
    """Seconds between the two keyframes that are furthest apart."""
    out = sh("ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries", "packet=pts_time,flags", "-of", "csv=p=0", path)
    keys = sorted(float(x.split(",")[0]) for x in out.splitlines() if ",K" in x and x[0].isdigit())
    return max((b - a for a, b in zip(keys, keys[1:])), default=probe(path)[1])


def names_of(path):
    """Kind, language and name of each track, and the names of the fonts."""
    out = sh("ffprobe", "-v", "error", "-show_entries", "stream=codec_type:stream_tags=language,title,filename", "-of", "json", path)
    found = []
    for x in json.loads(out)["streams"]:
        tags = {k.lower(): v for k, v in x.get("tags", {}).items()}
        found.append((x["codec_type"], *(tags.get(k) for k in ("language", "title", "filename"))))
    return found


def make_smooth_samples():
    """Three formats, with keyframes far apart or close together."""
    for name, codec, keyframe, more in (("slow.mkv", "libx264", "720", ()), ("other.mp4", "libx265", "480", ("-x265-params", "log-level=error:keyint=480:min-keyint=480:scenecut=0")),
                                        ("quick.mkv", "libx264", "24", ()), ("av1.mkv", "libaom-av1", "480", ("-cpu-used", "8"))):
        path = f"{WORK}/{name}"
        ff("-f", "lavfi", "-i", "testsrc2=s=640x360:r=24:d=30", "-f", "lavfi", "-i", "sine=440:d=30", "-f", "lavfi", "-i", "sine=880:d=30",
           "-map", "0", "-map", "1", "-map", "2", "-c:v", codec, "-preset", "ultrafast", "-g", keyframe, "-keyint_min", keyframe,
           "-sc_threshold", "0", *more, "-pix_fmt", "yuv420p", "-c:a", "aac",
           "-metadata:s:a:0", "language=tel", "-metadata:s:a:1", "language=eng", path)
        if name == "slow.mkv":
            # Subtitles, a font and names, which must all come along
            for file, text in (("smooth.srt", "1\n00:00:01,000 --> 00:00:04,000\nHello\n"), ("smooth.ttf", "not really a font")):
                with open(f"{WORK}/{file}", "w") as out:
                    out.write(text)
            ff("-i", path, "-i", f"{WORK}/smooth.srt", "-map", "0", "-map", "1", "-c", "copy", "-attach", f"{WORK}/smooth.ttf",
               "-metadata:s:t", "mimetype=application/x-truetype-font", "-metadata:s:v:0", "language=tel", "-metadata:s:v:0", "title=The picture",
               "-metadata:s:a:1", "title=Commentary", "-metadata:s:s:0", "language=eng", f"{WORK}/smooth_named.mkv")
            os.replace(f"{WORK}/smooth_named.mkv", path)


@step
def smooth_seeking():
    """Re-encodes one video and then three at once, of three formats, and checks what comes out."""
    start()
    if not find("Smooth seeking"):
        print("  not in this build")
        return
    folder = f"{DEV}/smooth"
    shell(f"mkdir -p {folder}")
    made = {name: f"{WORK}/{name}" for name in ("slow.mkv", "other.mp4", "quick.mkv", "av1.mkv")}
    if not PHONE:
        make_smooth_samples()
    for name, path in made.items():
        adb("push", path, f"{folder}/{name}")
        print("  made", name, probe(path), f"longest gap {longest_gap(path):.1f}s")
    shell(f"echo nothing > {folder}/not_a_video.mkv")

    def results(before, count, secs=600):
        """The new files, once no job is at work any more."""
        end, new, t = time.time() + secs, [], []
        while time.time() < end:
            new = [p for p in files_on_device(OUT) if p not in before and p.endswith(".mkv")]
            t = texts()
            if (len(new) >= count or any("failed" in x.lower() for x in t)) and not any(
                    re.search(r"re-encoding the picture|looking at the video|putting the tracks|running|queued|in queue|waiting|\d+%", x, re.I) for x in t):
                break
            time.sleep(4)
        time.sleep(2)
        return new, texts()

    def verify(tag, new, name):
        base = name.rsplit(".", 1)[0]
        mine = [p for p in new if os.path.basename(p) == f"{base} (smooth).mkv"]
        if not check(f"{tag}: '{name}' has a new copy", len(mine) == 1, str([os.path.basename(p) for p in new])):
            return
        dst = f"{WORK}/smooth_{base}.mkv"
        pull(mine[0], dst)
        old, got, gap = probe(made[name]), probe(dst), longest_gap(dst)
        check(f"{tag}: '{name}' has a jump point every second", gap <= 1.1, f"{longest_gap(made[name]):.1f}s before, {gap:.2f}s now")
        check(f"{tag}: '{name}' has every track and picture", got[0] == old[0] and got[2] == old[2] and abs(got[1] - old[1]) < 0.3,
              f"before {old}, now {got}")
        old, got = names_of(made[name]), names_of(dst)
        # MP4 always gives the picture a language, also when it says that it is unknown
        check(f"{tag}: '{name}' keeps the languages and names", [x for x in old if x[0] != "video"] == [x for x in got if x[0] != "video"]
              and (old[0][1] in (None, "und") or old[0] == got[0]), f"before {old}, now {got}")
        back = f"{WORK}/original_{name}"
        pull(f"{folder}/{name}", back)
        check(f"{tag}: the original '{name}' is unchanged", sha(back) == sha(made[name]), "")

    # One video
    before = set(files_on_device(OUT))
    start()
    screen("80_smooth_0_library")
    tap("Smooth seeking")
    t = screen("80_smooth_1_empty")
    check("smooth seeking: the page opens", "Add videos" in t and "Add folder" in t, str(t)[:200])
    tap("Add videos")
    picker_root("AA_In")
    picker_open("AA_In", "smooth")
    pick_in_list(["slow.mkv"])
    wait("Start 1 video", 60)
    t = screen("80_smooth_2_one", scrolls=2)
    check("smooth seeking: a slow video is seen as slow", "Needs it" in t and any(x.startswith("Jumps up to 30 s apart") for x in t), str(t)[:400])
    tap("Start 1 video")
    if find("Before you start"):
        screen("80_smooth_2a_warning")
        tap("Start anyway")
    wait("slow (smooth)", 20, contains=True)
    open_job("slow (smooth)")
    time.sleep(1)
    screen("80_smooth_3_progress")
    end = wait_job(["New copy ready", "failed", "Error"], 600)
    time.sleep(3)
    t = screen("80_smooth_4_result", scrolls=1)
    if not check("smooth seeking, one video: job finishes", end == "New copy ready", str(end)):
        app_log(60)
    check("smooth seeking: the result tells the longest jump", any("seconds apart" in x for x in t), str(t)[:300])
    verify("smooth seeking, one video", [p for p in files_on_device(OUT) if p not in before], "slow.mkv")
    crashed("smooth_seeking_one")

    # A folder of them
    before = set(files_on_device(OUT))
    start()
    tap("Smooth seeking")
    tap("Add folder")
    picker_root("AA_In")
    picker_open("AA_In", "smooth")
    use_this_folder()
    wait("Start 3 videos", 90)
    t = screen("81_smooth_1_folder", scrolls=3)
    check("smooth seeking: only the slow videos of a folder are chosen", "Start 3 videos" in t, str(t)[-200:])
    check("smooth seeking: a quick video is seen as smooth", "Already smooth" in t, str(t)[:500])
    check("smooth seeking: a file that is no video is left out", "Left out" in t, str(t)[:500])
    tap("Smaller", scrolls=2)
    tap("Start 3 videos")
    if find("Before you start"):
        tap("Start anyway")
    time.sleep(3)
    screen("81_smooth_2_queue")
    new, t = results(before, 3)
    screen("81_smooth_3_done")
    if not check("smooth seeking, a folder: three new videos", len(new) == 3, str(new) + str(t)[:300]):
        app_log(60)
    verify("smooth seeking, a folder", new, "other.mp4")
    verify("smooth seeking, AV1", new, "av1.mkv")
    print("  new files", new)
    crashed("smooth_seeking_folder")

    # Cancelled halfway
    before = set(files_on_device(OUT))
    if not PHONE:
        ff("-stream_loop", "39", "-i", made["slow.mkv"], "-map", "0", "-c", "copy", f"{WORK}/endless.mkv")
    # A fast phone needs more to do, or the job is over before it can be cancelled
    adb("push", f"{WORK}/busy.mkv" if PHONE else f"{WORK}/endless.mkv", f"{DEV}/endless_smooth.mkv", timeout=600)
    start()
    tap("Smooth seeking")
    tap("Add videos")
    picker_root("AA_In")
    picker_open("AA_In")
    pick_in_list(["endless_smooth.mkv"])
    wait("Start 1 video", 60)
    # The released app may not have it yet
    knows_window = bool(wait("small window", 5, contains=True))
    tap("Start 1 video")
    if find("Before you start"):
        tap("Start anyway")
    wait("endless_smooth (smooth)", 20, contains=True)
    open_job("endless_smooth (smooth)")
    wait("Re-encoding the picture", 40, contains=True)
    time.sleep(5)
    t = screen("82_smooth_1_running")
    check("smooth seeking: the page tells what it is doing", any("Re-encoding the picture" in x for x in t), str(t)[:300])

    def small_window():
        """Whether the app is in a small window over the home screen."""
        shell("input keyevent KEYCODE_HOME")
        time.sleep(4)
        return any("mWindowingMode=pinned" in part and PKG in part for part in shell("am stack list").split("RootTask id="))

    if knows_window:
        has_window = small_window()
        shot("82_smooth_1a_small_window")
        check("smooth seeking: a small window stays over another app", has_window, "")
        shell(f"am start -W -n {PKG}/{ACT}")
        t = texts() if wait("Re-encoding the picture", 20, contains=True) else texts()
        check("smooth seeking: the same page is there after the small window", any("Re-encoding the picture" in x for x in t), str(t)[:300])
    tap("Cancel job", scrolls=2)
    got = wait_status("endless_smooth", ("CANCELLED",), 20)
    time.sleep(2)
    screen("82_smooth_2_cancelled")
    left = shell(f"run-as {PKG} ls cache").split()
    check("smooth seeking: cancel leaves nothing behind",
          got == "CANCELLED" and not [x for x in left if x.startswith("smooth_")] and not (set(files_on_device(OUT)) - before), f"{got} {left}")
    if knows_window:
        check("smooth seeking: no small window without a job", not small_window(), "")
    shell(f"rm -f {DEV}/endless_smooth.mkv")
    crashed("smooth_seeking_cancel")


def choose_design(name):
    start()
    tap("Settings")
    tap(name, 5, contains=False)
    time.sleep(1)


@step
def the_blocks_design():
    """The second design, in blue and dark: every page, and one real job of each kind that is quick."""
    b = "Blocks: "
    try:
        choose_design("Blocks")
        tap("Blue", scrolls=2)
        tap("Dark", scrolls=2)
        t = screen("60_blocks_settings", scrolls=3)
        check(b + "Settings has every choice", {"Folder", "Size limit per part", "Screen stays on", "No battery limits",
                                                 "Copy parts first when merging"} <= set(t), str(t)[:500])
        start()
        t = screen("61_blocks_home")
        check(b + "the design and the colour are kept after a restart", find("New Split") is not None and len(t) > 3, str(t)[:200])
        open_pages((("Title cleanup rules", "62_blocks_rules"), ("Rename videos", "62_blocks_rename"),
                    ("How to use", "62_blocks_help"), ("Logs", "62_blocks_logs"), ("Licences", "62_blocks_licences")), b)
        for label, want, name in (("Smooth seeking", "Add videos", "63_blocks_smooth"), ("Default tracks", "Pick a file", "63_blocks_tracks")):
            start()
            tap(label, contains=True)
            time.sleep(1)
            t = screen(name)
            check(f"{b}{label} opens", any(want.lower() in x.lower() for x in t), str(t)[:200])

        shell(f"rm -rf {OUT}/*")
        split_job("64_blocks_split", byte=True)
        parts = sorted(p for p in files_on_device(OUT) if "part_" in p)
        if check(b + "a byte split writes its parts", len(parts) > 1, str(len(parts))):
            before = set(files_on_device(OUT))
            merge_job("65_blocks_merge", [os.path.basename(p) for p in parts], parts[0][len(OUT) + 1:].split("/")[:-1])
            new = [p for p in files_on_device(OUT) if p not in before]
            dst = f"{WORK}/blocks_merged.mkv"
            if new:
                pull(new[0], dst)
            check(b + "the parts give back the same file, byte for byte", bool(new) and sha(dst) == sha(f"{WORK}/src.mkv"), str(new)[:200])
        adb("push", f"{WORK}/src.mkv", f"{DEV}/blocks_tracks.mkv")
        set_default_tracks("blocks_tracks.mkv", f"{WORK}/src.mkv", "66_blocks_tracks")
        shell(f"rm -f {DEV}/blocks_tracks.mkv")

        start()
        tap("Jobs")
        t = screen("67_blocks_jobs", scrolls=1)
        check(b + "Jobs lists what was done", len(t) > 4, str(t)[:300])
        files = set(files_on_device(OUT))
        tap("More")
        tap("Select jobs")
        tap("Select all")
        screen("68_blocks_jobs_selected")
        n = next((n for n in nodes() if re.fullmatch(r"Delete \d+ jobs?", n.text or "")), None)
        if check(b + "all jobs can be selected", n is not None, str(texts())[:300]):
            tap_node(n)
            tap("Delete")
            time.sleep(1)
            screen("69_blocks_jobs_deleted")
            check(b + "all of them are deleted together, and the videos stay",
                  find("No jobs yet.") is not None and set(files_on_device(OUT)) == files, str(texts())[:300])
        crashed("the_blocks_design")
    finally:
        choose_design("Classic")
        tap("Light", scrolls=2)


ICONS = "com.splitandmerge.mkvslice.Icon"


def launcher_entries():
    """What a home screen finds for the app: the class of each entry, without the trial screen of test builds."""
    out = shell("cmd package query-activities --brief -a android.intent.action.MAIN "
                f"-c android.intent.category.LAUNCHER -p {PKG}")
    return [x.strip().split("/")[-1] for x in out.splitlines() if x.strip().startswith(PKG + "/") and not x.strip().endswith("SmoothTrialActivity")]


@step
def app_icon():
    """The icon on the home screen follows the picked drawing, the app design and the colour."""
    def pick(*labels):
        start()
        tap("Settings")
        for label in labels:  # in the order of the page, because it is only scrolled down
            tap(label, 3, scrolls=4)
            time.sleep(0.8)

    def leave_and_expect(icon, label):
        shell("input keyevent KEYCODE_HOME")
        found = []
        for _ in range(10):
            time.sleep(1)
            found = launcher_entries()
            if found == [ICONS + icon]:
                break
        check("app icon: " + label, found == [ICONS + icon], str(found))

    def app_list(name):
        """A picture of the phone's list of apps, where the icon shows."""
        w, h = (int(x) for x in re.findall(r"\d+", shell("wm size"))[-2:])
        shell(f"input swipe {w // 2} {h * 8 // 10} {w // 2} {h * 2 // 10} 250")
        time.sleep(2)
        shot(name)
        shell("input keyevent KEYCODE_HOME")

    try:
        # The name of the chosen colour stands above the dots, so a tap on it would choose nothing. Grey first, then teal
        pick("Classic", "Grey", "Teal", "Split film")
        leave_and_expect("FilmClassicTeal", "a new installation has Split film in teal")
        pick("Fanned cards")
        screen("70_app_icon_settings")
        check("app icon: stays while the app is open", launcher_entries() == [ICONS + "FilmClassicTeal"], str(launcher_entries()))
        leave_and_expect("CardsClassicTeal", "Fanned cards after leaving the app")
        app_list("71_app_icon_list_cards_teal")
        said = shell(f"am start -W -n {PKG}/{ICONS}CardsClassicTeal")
        time.sleep(2)
        check("app icon: the app opens from the new icon", find("Settings") is not None or find("New Split") is not None,
              said[-200:] + str(texts())[:200])
        pick("Blocks")
        leave_and_expect("CardsBlocksTeal", "follows the design")
        app_list("72_app_icon_list_cards_blocks_teal")
        pick("Blue")
        leave_and_expect("CardsBlocksBlue", "follows the colour")
        pick("Split film")
        screen("73_app_icon_settings_blocks")
        leave_and_expect("FilmBlocksBlue", "back to Split film, in the Blocks design")
        app_list("74_app_icon_list_film_blocks_blue")
        crashed("app_icon")
    finally:
        pick("Classic", "Teal", "Split film")
        leave_and_expect("FilmClassicTeal", "and back to the first one")


@step
def star_after_an_update():
    """The app asks for a star once after an update. Here the stored version is set back, as if the app were just updated."""
    question = "Do you like Video Splitter?"
    stored = "files/datastore/settings.preferences_pb"
    asked = b"star_asked_version_code\x12\x02\x18"

    def open_after_update():
        shell(f"am force-stop {PKG}")
        now = base64.b64decode(shell(f"run-as {PKG} base64 {stored}"))
        at = now.find(asked)
        if not check("star: the version that asked is kept", at >= 0, repr(now)[-300:]):
            return
        at += len(asked)
        before = base64.b64encode(now[:at] + bytes([now[at] - 1]) + now[at + 1:]).decode()
        shell(f"echo {before} | base64 -d | run-as {PKG} sh -c 'cat > {stored}'")
        start()

    start()
    check("star: a new installation is asked in the tour only", find(question) is None, str(texts())[:200])
    open_after_update()
    asks = wait(question) is not None
    screen("76_star_after_an_update")
    check("star: asks after an update", asks, str(texts())[:300])
    if asks:
        tap("Not now")
        check("star: 'Not now' closes it", wait("New Split") is not None and find(question) is None, str(texts())[:200])
    start()
    time.sleep(3)
    check("star: doesn't ask again in the same version", find(question) is None, str(texts())[:200])
    open_after_update()
    if wait(question):
        tap("Star on GitHub")
        time.sleep(4)
        top = shell("dumpsys activity activities | grep -m1 -i resumedactivity")
        check("star: the button opens the web browser", PKG not in top, top[-200:])
    start()
    time.sleep(3)
    check("star: and doesn't ask again after that", find(question) is None, str(texts())[:200])
    crashed("star_after_an_update")


@step
def tablet():
    global SIZE
    shell("wm size 1600x2560; wm density 320; settings put system accelerometer_rotation 0; "
          "settings put system user_rotation 0")
    SIZE = (1600, 2560)
    seen = []
    try:
        start()
        seen += screen("70_tablet_library")
        for label, name in (("Cleanup rules", "71_tablet_cleanup"), ("Rename videos", "72_tablet_rename")):
            start()
            tap("Settings")
            tap(label, 3, scrolls=4)
            time.sleep(1)
            seen += screen(name)
            crashed(name)
        start()
        n = find("Default tracks", contains=True) or find("Set Default Tracks", contains=True)
        if n:
            tap_node(n)
            seen += screen("73_tablet_defaults")
        for button in ("Split", "New Split"):  # above the list, and at the bottom
            start()
            tap(button)
            pick_file("AA_In", "My.Show.S01E01.1080p.WEB-DL.x264.mkv")
            time.sleep(3)
            t = screen("74_tablet_after_pick")
            check(f"tablet: the button '{button}' opens a video", "How to split" in t, str(t)[:200])
        seen += t
        seen += screen("75_tablet_split_config")
        for label, name in ((None, "library"), ("Cleanup rules", "cleanup"), ("Rename videos", "rename")):
            start()
            if label:
                tap("Settings")
                tap(label, 3, scrolls=4)
            shell("settings put system user_rotation 1")
            time.sleep(3)
            t = screen(f"76_tablet_sideways_{name}")
            check(f"tablet on its side: {name} keeps its page", len(t) > 3, str(t)[:200])
            seen += t
            shell("settings put system user_rotation 0")
            time.sleep(2)
        check("tablet: no title says '(Tablet)'", not any("(tablet)" in x.lower() for x in seen),
              str([x for x in seen if "(tablet)" in x.lower()]))
        crashed("tablet")
    finally:
        shell("settings put system user_rotation 0")
        phone()


@step
def tablet_problems():
    """A failed job, a missing output folder and an empty list on a tablet."""
    global SIZE
    shell("wm size 1600x2560; wm density 320; settings put system user_rotation 0")
    SIZE = (1600, 2560)
    try:
        new_copy("lost.mkv")
        start()
        tap("New Split")
        pick_file("AA_In", "lost.mkv")
        review_split()
        shell(f"rm {DEV}/lost.mkv")
        ns = nodes()
        left, right = find("Ready to split", ns).b[0], max(n.b[2] for n in ns if n.label == "Start")
        check("tablet: a sheet is at most 600 dp wide, in the middle", right - left <= 1200 and left > 160, f"from {left} to {right} of {SIZE[0]}")
        # The taskbar of a tablet is over the bottom of the app, where the buttons of a sheet are
        check("tablet: Start in the last look can be tapped", tap_away("Start", "Ready to split"), "")
        time.sleep(3)
        start()
        wait("Recent", 40)
        got = wait_status("lost", ("FAILED",), 20)
        tap("lost", contains=True)
        time.sleep(1)
        screen("77_tablet_failed_job")
        tap("Show technical details", scrolls=2)
        time.sleep(1)
        t = screen("78_tablet_failed_details")
        check("tablet: a failed job opens its details", got == "FAILED" and "Hide technical details" in t, f"{got} {str(t)[:200]}")

        tap("Jobs")
        hold("lost")
        screen("79_tablet_job_selected")
        check("tablet: Delete below the list can be tapped", tap_away("Delete 1 job", "1 selected"), "")
        tap("Delete")
        time.sleep(1)
        check("tablet: the selected job is off the list", find("lost", contains=True) is None, str(texts())[:300])

        shell(f"mv {OUT} {OUT}_away")
        start()
        tap("New Split")
        pick_file("AA_In", "defaults.mkv")
        wait("How to split", 25)
        tap("Start split", contains=True, scrolls=2)
        time.sleep(2)
        t = screen("79_tablet_folder_gone")
        check("tablet: a missing output folder gets a message", "Folder unavailable" in t, str(t)[:300])
        shell(f"mv {OUT}_away {OUT}")
        if "Folder unavailable" in t:
            tap("Cancel")
            tap("Start split", contains=True, scrolls=2)
            check("tablet: the split goes on when the folder is back", wait("Ready to split", 10) is not None)

        start(clear=True)
        # After its data is cleared, the app can stay on its opening logo for a while on a slow emulator, and
        # Android's question about notifications can come late and cover the page
        for _ in range(3):
            if wait("Skip", 40):
                break
            if find("Allow"):
                tap("Allow")
            else:
                start()
        tap("Skip")
        wait("Pick folder")
        tap("Pick folder")
        pick_folder("AA_Out")
        t = screen("79_tablet_empty")
        check("tablet: an empty list says how to start", any("No recent jobs" in x for x in t), str(t)[:200])
        crashed("tablet_problems")
    finally:
        phone()


def phone():
    global SIZE
    shell("wm size 1080x2340; wm density 420")
    SIZE = (1080, 2340)
    time.sleep(2)
    print("  Android", shell("getprop ro.build.version.release").strip(), "screen:", " ".join(shell("wm size; wm density").split()))


SIZE = (1080, 2340)


def results_ok(name):
    return any(n == name and ok for n, ok, _ in results)


def main():
    os.makedirs(SHOTS, exist_ok=True)
    phone()
    shell("settings put global window_animation_scale 0; settings put global animator_duration_scale 0; "
          "settings put global transition_animation_scale 0; settings put global hide_error_dialogs 1; "
          "wm dismiss-keyguard")
    n = find("Wait")  # a busy emulator says that its own launcher is slow
    if n:
        tap_node(n)
    adb("logcat", "-c", "-b", "crash")
    make_samples()
    wanted = os.environ.get("STEPS", "").split()
    for f in STEPS:
        if wanted and f is not first_run and f.__name__ not in wanted:
            continue
        if f is not first_run and not results_ok("library opens after the folder is chosen"):
            check(f.__name__ + ": walk completes", False, "the library could not be reached")
            continue
        print(f"\nSTEP {f.__name__}", flush=True)
        t0 = time.time()
        try:
            f()
        except Exception as e:
            shot("error_" + f.__name__)
            check(f.__name__ + ": walk completes", False, repr(e)[:700])
            if not isinstance(e, LookupError):
                traceback.print_exc(file=sys.stdout)
            crashed(f.__name__)
        print(f"STEP {f.__name__} took {time.time() - t0:.0f}s", flush=True)
    log = shell(f"run-as {PKG} sh -c 'cat cache/logs/* 2>/dev/null' | grep -iE 'error|fail|exception|warn' | tail -n 60")
    print("\nAPP LOG (problems)\n" + log)
    bad = [r for r in results if not r[1]]
    print(f"\nSUMMARY {len(results) - len(bad)} passed, {len(bad)} failed")
    for n, ok, d in results:
        print(f"  {'PASS' if ok else 'FAIL'} {n} : {d}")
    return 1 if bad and "--strict" in sys.argv else 0


if __name__ == "__main__":
    sys.exit(main())

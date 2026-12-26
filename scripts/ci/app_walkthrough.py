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
import hashlib
import os
import re
import subprocess
import sys
import time
import traceback
import xml.etree.ElementTree as ET

PKG = "com.splitandmerge.mkvslice.debug"
ACT = "com.splitandmerge.mkvslice.MainActivity"
WORK = "walkthrough"
SHOTS = os.path.join(WORK, "screenshots")
# These names sort first, so the picker shows them without scrolling
DEV = "/sdcard/AA_In"
OUT = "/sdcard/AA_Out"
results = []


def sh(*a, timeout=120):
    try:
        r = subprocess.run(a, capture_output=True, text=True, timeout=timeout, errors="replace")
        return r.stdout + (r.stderr if r.returncode else "")
    except subprocess.TimeoutExpired:
        return "TIMEOUT"


def adb(*a, timeout=120):
    return sh("adb", *a, timeout=timeout)


def shell(cmd, timeout=120):
    return adb("shell", cmd, timeout=timeout)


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


def nodes():
    for _ in range(4):
        raw = adb("exec-out", "uiautomator", "dump", "/dev/tty", timeout=40)
        i, j = raw.find("<?xml"), raw.rfind("</hierarchy>")
        if i >= 0 and j > 0:
            try:
                return [Node(n) for n in ET.fromstring(raw[i:j + 12]).iter("node")]
            except ET.ParseError:
                pass
        time.sleep(1)
    return []


def texts(ns=None):
    return [n.label for n in (ns if ns is not None else nodes()) if n.label]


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


def back():
    shell("input keyevent 4")
    time.sleep(1.0)


def shot(name):
    os.makedirs(SHOTS, exist_ok=True)
    with open(os.path.join(SHOTS, name + ".png"), "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)


def screen(name, scrolls=0):
    """Prints and photographs the current screen, then returns every text on it."""
    seen = []
    for i in range(scrolls + 1):
        ns = nodes()
        shot(f"{name}{'' if i == 0 else '_' + str(i)}")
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
    shell(f"am start -W -n {PKG}/{ACT}")
    time.sleep(3)
    if clear and find("Allow"):  # Android 13 and later ask about notifications
        screen("00_notifications")
        tap("Allow")
    n = find("Interrupted Change Detected")
    if n:
        screen("00_interrupted_change")
        tap("Dismiss")


def crashed(name):
    log = adb("logcat", "-d", "-b", "crash")
    adb("logcat", "-c", "-b", "crash")
    if ("FATAL EXCEPTION" in log or "Fatal signal" in log) and (PKG in log or ".mkvslice.debug" in log):
        print("CRASH " + name + "\n" + log[-2500:], flush=True)
        check(name + ": no crash", False, "the app crashed")
    if f"ANR in {PKG}" in adb("logcat", "-d", "-s", "ActivityManager:E"):
        check(name + ": app keeps responding", False, "Android reported that the app stopped responding")


# ---- system file picker -------------------------------------------------------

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
            n = next((x for x in nodes() if x.rid.endswith("breadcrumb_text") and "sdk_" in x.label), None)
            if n:
                shell(f"input swipe {n.xy[0]} {n.xy[1]} {n.xy[0]} {n.xy[1]} 60")
                if in_list(folder, 5):
                    return
        end = time.time() + 6
        while time.time() < end:
            # The path bar behind the drawer repeats the storage name; the drawer's own entries are titles
            ns = [x for x in nodes() if x.rid.endswith("id/title")]
            for key in ("sdk_gphone", "Android SDK built", "Internal storage", "sdk_"):
                hit = find(key, ns, contains=True)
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
            for x in nodes():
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

STEPS = []


def step(f):
    STEPS.append(f)
    return f


@step
def first_run():
    start(clear=True)
    t = screen("01_first_run")
    check("first run asks for a folder", "Pick folder" in t, "")
    tap("Pick folder")
    screen("02_folder_picker")
    pick_folder("AA_Out")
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
    for label, name in (("Title Cleanup Patterns", "05_cleanup_patterns"), ("View diagnostic logs", "06_logs"),
                        ("Open Source Notices", "07_oss_notices"), ("How to Use / Help", "08_help"),
                        ("Rename Videos", "09_rename_home")):
        try:
            start()
            tap("Settings")
            tap(label, 3, scrolls=6)
            time.sleep(1.5)
            t = screen(name, scrolls=2)
            check(f"{label} opens", len(t) > 2 and label is not None, f"{len(t)} texts")
        except Exception as e:
            check(f"{label} opens", False, repr(e)[:300])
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


def split_job(tag, byte=False, leave_out=None):
    start()
    tap("Split", last=True)
    screen(f"{tag}_1_picker")
    pick_file("AA_In", "My.Show.S01E01.1080p.WEB-DL.x264.mkv")
    time.sleep(3)
    t = screen(f"{tag}_2_after_pick", scrolls=1)
    if "Configure Split" in t:
        tap("Configure Split", scrolls=2)
        time.sleep(1)
    t = screen(f"{tag}_3_config", scrolls=2)
    check(f"{tag}: config hides raw storage links", not any("content://" in x for x in t),
          "; ".join(x for x in t if "content://" in x)[:160])
    if leave_out:
        tap("Choose", scrolls=3)
        t = screen(f"{tag}_3a_tracks", scrolls=2)
        tap(leave_out, contains=True, scrolls=2)
        for _ in range(3):
            if any(x.startswith("Kept:") for x in texts()):
                break
            scroll(False)
        t = screen(f"{tag}_3b_left_out")
        check(f"{tag}: says what is kept", any(x.startswith("Kept:") for x in t), str(t)[:200])
    if byte:
        for _ in range(3):
            scroll(False)
        sw = [n for n in nodes() if n.cls in ("Switch", "CheckBox") or "Transport" in n.text]
        print("  switches:", [(n.cls, n.text, n.b) for n in sw])
        target = next((n for n in sw if n.cls in ("Switch", "CheckBox")), None)
        if target:
            tap_node(target)
        else:
            lab = find("Transport (byte-exact) split")
            shell(f"input tap {SIZE[0] - 90} {lab.xy[1]}")
            time.sleep(1)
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
    tap("Continue", scrolls=4)
    time.sleep(1)
    screen(f"{tag}_4_confirm", scrolls=1)
    tap("Start Lossless Split", scrolls=3)
    end = wait_job(["Completed Successfully", "Failed", "Error", "couldn't"], 150)
    screen(f"{tag}_5_result", scrolls=1)
    if end != "Completed Successfully":
        app_log(70)
    check(f"{tag}: job finishes", end == "Completed Successfully", str(end))
    crashed(tag)
    return end == "Completed Successfully"


def pull_all(sub):
    d = os.path.join(WORK, sub)
    os.makedirs(d, exist_ok=True)
    got = []
    for p in files_on_device(OUT):
        dst = os.path.join(d, p[len(OUT) + 1:].replace("/", "__"))
        adb("pull", p, dst)
        got.append((p, dst))
    for p, dst in got:
        print("  file", p, os.path.getsize(dst) if os.path.exists(dst) else "missing")
    return got


@step
def split_structural():
    if split_job("10_split"):
        n = find("Share")
        if n:
            tap_node(n)
            time.sleep(1.5)
            t = texts()
            check("split result: Share opens something", "Split Result" not in t, "")
            if "Split Result" not in t:
                back()
        try:
            tap("Merge these parts back", 5, scrolls=2)
            time.sleep(6)
            t = screen("10_split_6_merge_back", scrolls=1)
            listed = {x for x in t if re.search(r"part\d+", x)}
            check("split result: Merge these parts back lists the parts", len(listed) > 1, str(sorted(listed))[:200])
        except LookupError as e:
            check("split result: Merge these parts back lists the parts", False, str(e)[:200])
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
    tap("Merge", last=True)
    time.sleep(1)
    screen(f"{tag}_1_order_empty")
    tap("Add Part")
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
    tap("Continue to Merge Config", scrolls=2)
    time.sleep(1)
    t = screen(f"{tag}_3_config")
    check(f"{tag}: config hides raw storage links", not any("content://" in x for x in t),
          "; ".join(x for x in t if "content://" in x)[:160])
    tap("Start Merge", scrolls=2)
    end = wait_job(["Merging Completed", "Merge Complete", "Failed", "Error", "couldn't"], 150)
    screen(f"{tag}_4_result", scrolls=1)
    if not end or "Merg" not in end:
        app_log(70)
    check(f"{tag}: job finishes", bool(end) and "Merg" in end, str(end))
    crashed(tag)
    return end


@step
def merge_structural():
    parts = [p for p in files_on_device(OUT) if re.search(r"part\d+.*\.mkv$", p)]
    lists = [p for p in files_on_device(OUT) if p.endswith(".split.json")]
    check("split: the list of parts is in the parts' folder",
          bool(lists) and all(os.path.dirname(p) in {os.path.dirname(x) for x in parts} for p in lists), str(lists))
    parts.sort()
    if len(parts) < 2:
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
    if find("Play Video"):
        tap("Play Video")
        time.sleep(2)
        check("merge result: Play Video opens something", "Merge Result" not in texts(), "")
        start()
    new = [p for p in files_on_device(OUT) if p not in before and p.endswith(".mkv")]
    print("  new files", new)
    if not check("merge: output file exists", bool(new), str(new)):
        return
    dst = f"{WORK}/merged.mkv"
    adb("pull", new[0], dst)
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
        adb("pull", new[0], dst)
        check("byte merge: identical to the source", sha(dst) == sha(f"{WORK}/src.mkv"), os.path.basename(new[0]))
    else:
        check("byte merge: output file exists", False, "")


@step
def default_tracks():
    start()
    tap("Set defaults", contains=True)
    time.sleep(1)
    t = screen("40_defaults_home")
    tap("Select MKV File")
    pick_file("AA_In", "defaults.mkv")
    time.sleep(3)
    t = screen("41_defaults_list")
    tap("defaults.mkv", contains=True)
    time.sleep(1)
    screen("42_defaults_editor", scrolls=1)
    ns = nodes()
    eng = [n for n in ns if n.text.startswith("Track ") and re.search(r"\(ENG?\)", n.text)]
    print("  english rows", [(n.text, n.b) for n in eng])
    if eng:
        tap_node(eng[0])
    if find("Confirm"):
        tap("Confirm")
    t = screen("43_defaults_ready", scrolls=1)
    lab = next((x for x in t if x.lower().startswith("apply") and "similar" not in x.lower()), None)
    if lab:
        tap(lab)
        time.sleep(3)
        n = find("Apply") or find("Confirm") or find("Continue")
        if n:
            screen("43b_defaults_confirm")
            tap_node(n)
        wait("Processing Results Summary", 40)
    screen("44_defaults_result", scrolls=1)
    dst = f"{WORK}/defaults_after.mkv"
    adb("pull", f"{DEV}/defaults.mkv", dst)
    s, m = probe(f"{WORK}/src.mkv"), probe(dst)
    changed = sha(dst) != sha(f"{WORK}/src.mkv")
    print(sh("mkvmerge", "-i", dst))
    head = sh("ffprobe", "-v", "error", "-show_entries", "stream=index:stream_tags=language:stream_disposition=default", "-of", "csv=p=0", dst)
    print("  default flags after:", head.replace("\n", " "))
    check("default tracks: the change is written", changed, "")
    check("default tracks: the video still opens", s == m, f"changed={changed} source {s} after {m}")
    crashed("default_tracks")


@step
def rename_videos():
    for turn in (1, 2):
        if turn == 1:
            start()
            tap("Settings")
            tap("Rename Videos", 3, scrolls=6)
            time.sleep(1)
        t = screen(f"50_rename_{turn}_home", scrolls=1)
        tap("Select Directory")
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
                  any(re.match(r"Rename \(\d", x) for x in t), "")
        if not any(re.match(r"Rename \(\d", x) for x in t) and find("Collapse"):
            tap("Collapse")
            time.sleep(1)
            t = screen(f"51_rename_{turn}_preview_collapsed", scrolls=1)
        if turn == 1:
            lab = next((x for x in t if re.match(r"Rename( Selected)? \(\d", x)), None)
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
                  "Six Movie (2026).mkv" in t and "Rename (1)" in t, "")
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
    tap("Split", last=True)
    pick_file("AA_In", "gone.mkv")
    time.sleep(3)
    tap("Configure Split", scrolls=2)
    tap("Continue", scrolls=4)
    time.sleep(1)
    shell(f"mv {f} {f}.bak")
    tap("Start Lossless Split", scrolls=3)
    end = wait_job(["Completed Successfully", "Failed", "Error"], 60)
    screen("61_failed_progress")
    check("failed job: says that it failed", end in ("Failed", "Error"), str(end))
    start()
    ns = nodes()
    row = find("gone", ns, contains=True) or find("Failed", ns, contains=True)
    if not check("failed job: is in the library", bool(row), str(texts(ns))[:300]):
        return
    tap_node(row)
    t = screen("62_failed_details")
    if not check("failed job: tapping it opens the details", "Error Message" in t, ""):
        return
    shell(f"mv {f}.bak {f}")
    before = set(files_on_device(OUT))
    tap("Retry", scrolls=1)
    time.sleep(20)
    screen("63_after_retry")
    check("failed job: Retry makes the parts", len(set(files_on_device(OUT)) - before) > 1, "")
    crashed("failed_job")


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
            adb("pull", p, dst)
            got = probe(dst)
            check("tracks: only the subtitle that was left out is missing",
                  sorted(got[0] + ["subtitle"]) == sorted(src[0]), f"{got[0]}, source {src[0]}")


@step
def split_several():
    """Picks two videos at once. Each one is split by a job of its own."""
    before = set(files_on_device(OUT))
    start()
    tap("Split", last=True)
    pick_files("AA_In", ["My.Show.S01E01.1080p.WEB-DL.x264.mkv", "defaults.mkv"])
    time.sleep(3)
    t = screen("65_several_1", scrolls=3)
    if not check("several videos: one screen for all of them", "Split Several Videos" in t, str(t)[:300]):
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


@step
def tablet():
    global SIZE
    shell("wm size 1600x2560; wm density 320; settings put system user_rotation 0")
    SIZE = (1600, 2560)
    try:
        start()
        screen("70_tablet_library")
        for label, name in (("Title Cleanup Patterns", "71_tablet_cleanup"), ("Rename Videos", "72_tablet_rename")):
            start()
            tap("Settings")
            tap(label, 3, scrolls=4)
            time.sleep(1)
            screen(name)
            crashed(name)
        start()
        n = find("Set defaults", contains=True) or find("Set Default Tracks", contains=True)
        if n:
            tap_node(n)
            screen("73_tablet_defaults")
        start()
        n = find("Split", last=True) or find("New Split", contains=True, last=True)
        tap_node(n)
        pick_file("AA_In", "My.Show.S01E01.1080p.WEB-DL.x264.mkv")
        time.sleep(3)
        t = screen("74_tablet_after_pick")
        if "Configure Split" in t:
            tap("Configure Split", scrolls=2)
            time.sleep(1)
        screen("75_tablet_split_config")
        crashed("tablet")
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
          "input keyevent 82")
    n = find("Wait")  # a busy emulator says that its own launcher is slow
    if n:
        tap_node(n)
    adb("logcat", "-c", "-b", "crash")
    make_samples()
    for f in STEPS:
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

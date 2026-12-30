#!/usr/bin/env python3
"""Tests the app on a real phone through adb, the way app_walkthrough.py does on an emulator.

The computer needs only Python 3 and adb. The test app has an id of its own, so the released app and its data
stay as they are. The script works in /sdcard/AA_In and /sdcard/AA_Out alone, stops when those folders exist
and aren't its own, prints and photographs nothing that belongs to the phone's owner, and puts back the
settings it changes. What it prints and photographs stays on this computer.

  python phone_test.py --model SM-G990E   test on the connected phone of that model
  python phone_test.py --model SM-G990E --restore   only put the settings back and delete the test's folders
  python3 phone_test.py --make-samples    make the videos, on a computer with ffmpeg and mkvmerge
"""
import json
import os
import re
import subprocess
import sys
import threading
import time
import traceback

os.environ["REAL_PHONE"] = "1"
os.environ.setdefault("APP_ID", "com.splitandmerge.mkvslice.redesign")
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import app_walkthrough as w  # noqa: E402
from app_walkthrough import PKG, adb, check, find, nodes, screen, shell, start, tap, tap_node, texts, wait  # noqa: E402
from mkv_facts import Facts  # noqa: E402

FACTS = os.path.join(w.WORK, "facts.json")
SAVED = "phone_settings.json"
MARKER = f"{w.DEV}/.made_by_the_splitter_test"
OWN_FOLDERS = (w.DEV, w.OUT)
SETTINGS = (("global", "window_animation_scale", "0"), ("global", "transition_animation_scale", "0"),
            ("global", "animator_duration_scale", "0"), ("global", "stay_on_while_plugged_in", "7"),
            ("system", "accelerometer_rotation", "0"), ("system", "user_rotation", "0"))
IS_EMULATOR = False
unseen = []


def not_seen(name, why):
    """Something that was over before it could be looked at. It is neither passed nor failed."""
    unseen.append((name, why))
    print(f"CHECK NOT SEEN {name} : {why}", flush=True)


# ---- the videos -----------------------------------------------------------------

def make_samples():
    """Made once, on a computer with ffmpeg. The phone's computer gets them with their facts beside them."""
    os.makedirs(w.WORK, exist_ok=True)
    w.shell = lambda *a, **k: ""  # there is no phone here
    w.adb = w.shell
    w.make_samples()
    w.make_smooth_samples()
    # 40 minutes, so that a fast phone needs a while for it. Its pictures repeat, so that it packs well
    piece, busy = os.path.join(w.WORK, "piece.mkv"), os.path.join(w.WORK, "busy.mkv")
    w.ff("-f", "lavfi", "-i", "testsrc2=s=1280x720:r=24:d=30", "-f", "lavfi", "-i", "sine=440:d=30", "-f", "lavfi", "-i",
         "sine=880:d=30", "-map", "0", "-map", "1", "-map", "2", "-c:v", "libx264", "-preset", "veryfast", "-crf", "34",
         "-g", "120", "-keyint_min", "120", "-sc_threshold", "0", "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "48k",
         "-metadata:s:a:0", "language=jpn", "-metadata:s:a:1", "language=eng", piece)
    w.ff("-stream_loop", "79", "-i", piece, "-map", "0", "-c", "copy", busy)
    os.remove(piece)
    facts = {}
    for name in sorted(os.listdir(w.WORK)):
        if name.endswith((".mkv", ".mp4")):
            path = os.path.join(w.WORK, name)
            facts[name] = {"probe": w.probe(path), "gap": w.longest_gap(path), "names": w.names_of(path)}
            if name.endswith(".mkv"):  # the reader for the phone's computer has to agree with ffprobe
                mine = Facts(path)
                assert mine.probe() == w.probe(path), (name, mine.probe(), w.probe(path))
                assert abs(mine.longest_gap() - w.longest_gap(path)) < 0.01 and mine.names() == w.names_of(path), name
    with open(FACTS, "w", encoding="utf-8") as f:
        json.dump(facts, f, indent=1)
    print("made", *facts)


def known(path):
    name = os.path.basename(path)
    return facts_of_samples.get(name) if os.path.dirname(path) == w.WORK else None


facts_of_samples = {}


def probe(path):
    if known(path):
        kinds, seconds, frames = known(path)["probe"]
        return kinds, seconds, frames
    try:
        return Facts(path).probe()
    except (OSError, ValueError, IndexError) as e:
        print("  can't be read:", os.path.basename(path), repr(e)[:200])
        return [], 0.0, 0


def push_samples():
    shell(f"mkdir -p {w.DEV}/rename {w.OUT}; touch {MARKER}")
    for name in ("My.Show.S01E01.1080p.WEB-DL.x264.mkv", "defaults.mkv"):
        adb("push", f"{w.WORK}/src.mkv", f"{w.DEV}/{name}")
    for name in ("One.Movie.2021.1080p.BluRay.x264.mkv", "Two.Movie.2022.720p.WEBRip.x265.mkv"):
        adb("push", f"{w.WORK}/s.srt", f"{w.DEV}/rename/{name}")
    adb("push", f"{w.WORK}/busy.mkv", f"{w.DEV}/busy.mkv", timeout=600)


# ---- the notification -------------------------------------------------------------

WORDS = "Splitting|Merging|Setting default tracks|Smooth seeking"
TITLE = re.compile(rf"({WORDS})(?: · (\d+)%)?")


def notification():
    """The title, bar, text and buttons of this app's notification. No other app's is looked at."""
    # Android's own list of what is shown now. Samsung's long report also has a line about one that is gone,
    # and after that line come the words of another app's
    shown = shell("cmd notification list")
    if "|" in shown and f"|{PKG}|" not in shown:
        return None
    for block in shell("dumpsys notification --noredact").split("NotificationRecord(")[1:]:
        if f"pkg={PKG} " not in block:
            continue

        def field(name):
            m = re.search(rf"android\.{name}=\w+ \((.*?)\)$", block, re.M)
            return m[1] if m else ""
        return {"title": field("title"), "text": field("text"), "bar": field("progress"), "most": field("progressMax"),
                "buttons": re.findall(r'\[\d+\] "([^"]+)"', block)}
    return None


def wait_percent(above=0, secs=300):
    """The notification, once it says more than so many percent."""
    end, last = time.time() + secs, None
    while time.time() < end:
        n = notification()
        m = TITLE.fullmatch(n["title"]) if n else None
        if n and n != last:
            print("  notification:", n, flush=True)
            last = n
        if m and m[2] and int(m[2]) > above:
            return n, int(m[2])
        time.sleep(1)
    return last, 0


class TitlesSeen:
    """Notes down every title of the notification while something runs."""

    def __enter__(self):
        self.titles, self.is_on = [], True
        self.thread = threading.Thread(target=self.look, daemon=True)
        self.thread.start()
        return self

    def look(self):
        while self.is_on:
            n = notification()
            if n and n["title"] not in self.titles:
                self.titles.append(n["title"])
            time.sleep(0.2)

    def __exit__(self, *_):
        self.is_on = False
        self.thread.join(30)

    def check(self, work):
        mine = [t for t in self.titles if t.startswith(work)]
        name = f"notification: {work} shows its percent"
        if not mine or not any("%" in t for t in mine):
            not_seen(name, f"the job was over too soon; titles seen: {mine}")
        else:
            check(name, all(TITLE.fullmatch(t) for t in mine), str(mine)[:300])


def in_front(secs=8):
    end = time.time() + secs
    while time.time() < end:
        if PKG in shell("dumpsys activity activities | grep -m1 -i resumedactivity"):
            return True
        time.sleep(0.5)
    return False


def own_button(ns, title, label):
    """The button of this app's own notification, never one of another app that stands under it."""
    ours = (PKG, "android", "com.android.systemui")
    end = min([n.b[1] for n in ns if n.pkg not in ours and n.label and n.b[1] > title.b[1]] + [title.b[1] + 900])
    hit = [n for n in ns if n.label.lower() == label.lower() and n.pkg in (PKG, title.pkg)
           and title.b[1] <= n.b[1] < end and n.b[2] > n.b[0]]
    return hit[0] if len(hit) == 1 else None


def in_the_shade(label, below=None):
    """Pulls the notifications down and finds a word of this app's own one. Nothing of another app is printed or touched."""
    saw, opened = [], False
    for turn in range(6):
        shell("cmd statusbar expand-notifications")  # a swipe at the end of the list closes it
        time.sleep(1.5)
        ns = nodes()
        # How many texts there were and of which app, and in words only what this app itself wrote
        saw.append(f"{sum(bool(n.label) for n in ns)} texts of {sorted({n.pkg for n in ns})}, own: {[n.label for n in ns if n.pkg == PKG and n.label]}")
        # Its texts can carry the app's own name or the system's, as the maker likes. So the list itself has to be there
        is_open = any(n.pkg == "com.android.systemui" for n in ns)
        title = next((n for n in ns if is_open and TITLE.match(n.text)), None)
        if title and below is None:
            print("  found in the list, written by", title.pkg)
            return title
        if title:
            near = own_button(ns, title, label)
            if near:
                return near
            fold = [n for n in ns if n.desc.lower() == "expand" and abs(n.xy[1] - title.xy[1]) < 200]
            if fold and not opened:
                opened = True
                tap_node(fold[0])
                continue
            # some makers have no arrow there: a short pull on the notification opens it
            opened = True
            x, y = title.xy
            shell(f"input swipe {x} {y} {x} {y + 300} 500")
            time.sleep(1)
            ns = nodes()
            title = next((n for n in ns if TITLE.match(n.text)), None)
            near = title and own_button(ns, title, label)
            if near:
                return near
            continue
        w.scroll(down=turn < 4)
    print("  the list that you pull down:", *saw, sep="\n    ")
    shell("cmd statusbar collapse")
    return None


def cancel_in_the_app(name):
    start_without_stopping()
    if w.job_status(name) == "RUNNING":
        w.open_job(name)
        tap("Cancel job", scrolls=2)


def notification_with_percent():
    """A long job of Smooth seeking, watched in the notification: in the app, behind the home screen, tapped, cancelled."""
    start()
    w.start_smooth("busy.mkv")
    n, first = wait_percent()
    check("notification: Smooth seeking shows its percent", first > 0, str(n))
    if not first:
        return
    check("notification: the bar has the same percent", n["bar"] == str(first) and n["most"] == "100", str(n))
    check("notification: it says which video, and has Cancel", "busy" in n["text"] and "Cancel" in n["buttons"], str(n))
    shell("input keyevent 3")
    time.sleep(1)
    n, later = wait_percent(above=first + 1)
    check("notification: the percent goes up while the app is in the background", later > first + 1 and not in_front(1), f"{first} then {later}")
    n = in_the_shade("")
    if n is None and not IS_EMULATOR:
        # Android has it, as the checks before this one show. The list itself belongs to the maker of the phone
        for name in ("it is in the list that you pull down", "a tap opens the app", "Cancel stops the job"):
            not_seen("notification: " + name, "this phone's list couldn't be read")
        cancel_in_the_app("busy")
        w.wait_status("busy", ("CANCELLED",), 20)
        time.sleep(1)
        check("notification: it goes away with the job", notification() is None, str(notification()))
        return
    if check("notification: it is in the list that you pull down", n is not None, n.text if n else ""):
        tap_node(n)
        check("notification: a tap opens the app", in_front(), "")
        shell("input keyevent 3")
        n = in_the_shade("Cancel", below=True)
        if check("notification: Cancel can be reached", n is not None, ""):
            tap_node(n)
    shell("cmd statusbar collapse")
    start_without_stopping()
    got = w.wait_status("busy", ("CANCELLED",), 20)
    screen("90_cancelled_in_the_notification")
    check("notification: Cancel stops the job", got == "CANCELLED", str(got))
    check("notification: it goes away with the job", notification() is None, str(notification()))
    check("notification: the cancelled job leaves no half video", not [p for p in w.files_on_device(w.OUT) if "busy" in p], "")
    w.crashed("notification")


def start_without_stopping():
    shell(f"am start -W -n {PKG}/{w.ACT}")
    time.sleep(2)
    w.to_library()


def the_percent_of_every_kind_of_job():
    """Splits the long video, joins its parts again and changes its default track, and notes the titles meanwhile."""
    start()
    before = set(w.files_on_device(w.OUT))
    with TitlesSeen() as seen:
        w.queue_split("busy.mkv")
        end = w.wait_job([w.SPLIT_DONE, "failed", "Error"], 240)
    screen("91_long_split")
    check("long split: it finishes", end == w.SPLIT_DONE, str(end))
    seen.check("Splitting")
    tap("Merge back", 5, scrolls=2)
    time.sleep(6)
    with TitlesSeen() as seen:
        tap("Next", scrolls=2)
        time.sleep(1)
        tap(next((x for x in texts() if re.fullmatch(r"Join \d+ parts", x)), "Start merge"), scrolls=2)
        end = w.wait_job([w.MERGE_DONE, "failed", "Error", "couldn't"], 240)
    screen("92_long_merge")
    check("long merge: it finishes", end == w.MERGE_DONE, str(end))
    seen.check("Merging")
    if end == w.MERGE_DONE:
        leave_the_result("merge result", "Joined without loss")
    new = [p for p in set(w.files_on_device(w.OUT)) - before if p.endswith(".mkv") and "part" not in os.path.basename(p)]
    if check("long merge: there is one new video", len(new) == 1, str([os.path.basename(p) for p in new])):
        dst = f"{w.WORK}/busy_merged.mkv"
        w.pull(new[0], dst)
        s, m = probe(f"{w.WORK}/busy.mkv"), probe(dst)
        check("long merge: every track is there, and every picture but for a few at the cuts", s[0] == m[0] and abs(s[2] - m[2]) <= 9, f"{s} {m}")
    with TitlesSeen() as seen:
        w.set_default_tracks("busy.mkv", f"{w.WORK}/busy.mkv", "93_long_defaults")
    seen.check("Setting default tracks")
    adb("push", f"{w.WORK}/busy.mkv", f"{w.DEV}/busy.mkv", timeout=600)
    shell(f"rm -rf {w.OUT}/busy*")  # the next steps look at every part in this folder
    w.crashed("long_jobs")


# ---- small things, each on its own ----------------------------------------------------

def jobs_go_on_after_closing():
    w.new_copy("closed.mkv")
    start()
    w.start_smooth("busy.mkv")
    w.queue_split("closed.mkv")
    wait("Remove from queue", 10)
    start()  # this ends the app first
    got = w.wait_status("closed", ("DONE", "FAILED", "CANCELLED"), 90)
    screen("94_after_closing")
    check("closed during jobs: the waiting job goes on at the next start", got == "DONE", str(got))
    got = w.job_status("busy")
    check("closed during jobs: the job that was stopped says so", got == "FAILED", str(got))


def an_opened_video_opens_once():
    shell("content call --uri content://media --method scan_volume --arg external_primary")
    time.sleep(3)
    rows = shell("content query --uri content://media/external/video/media --projection _id:_display_name "
                 "--where \"_display_name='defaults.mkv'\"")
    hit = re.search(r"_id=(\d+), _display_name=defaults\.mkv", rows)
    if not hit:
        raise LookupError("Android's list of videos doesn't have defaults.mkv")
    shell(f"am force-stop {PKG}")
    shell(f"am start -W -a android.intent.action.VIEW -t video/x-matroska --grant-read-uri-permission "
          f"-d content://media/external/video/media/{hit[1]} -n {PKG}/{w.ACT}")
    ok = wait("How to split", 25) is not None
    try:
        shell("settings put system user_rotation 1")
        time.sleep(4)
        t = screen("95_opened_sideways")
        check("opened from another app: the page stays when the phone is turned", ok and len(t) > 3, str(t)[:200])
        shell("settings put system user_rotation 0")
        time.sleep(3)
        w.back()
        time.sleep(2)
        check("opened from another app: one step back is Home, so it opened once", find("New Split") is not None, str(texts())[:200])
        shell("settings put system user_rotation 1")
        time.sleep(4)
        t = screen("95_home_sideways")
        check("opened from another app: it doesn't come back when the phone is turned",
              "How to split" not in t and find("New Split") is not None, str(t)[:200])
    finally:
        shell("settings put system user_rotation 0")
        time.sleep(2)
    if IS_EMULATOR:  # on a phone the list of recent apps shows its owner's
        w.back()
        shell("input keyevent 187")
        time.sleep(3)
        shell(f"input tap {w.SIZE[0] // 2} {w.SIZE[1] // 2}")
        time.sleep(4)
        t = texts()
        if in_front(2):
            check("opened from another app: it doesn't come back from the recent apps", "How to split" not in t, str(t)[:200])
        else:
            not_seen("opened from another app: from the recent apps", "the app could not be reached there")


def keeps_the_screen_on():
    """Whether this app's window asks for a screen that stays on."""
    for block in re.split(r"\n\s*Window #", shell("dumpsys window windows")):
        if re.match(rf"\d+ Window{{[^}}]*{re.escape(PKG)}/", block):
            # Most phones write the names of the flags, and some write one number in base 16
            number = re.search(r"\bfl=#?([0-9a-f]{6,8})\b", block)
            print("  the window's flags:", *re.findall(r"\bfl=[^\n]*", block)[:1], flush=True)
            return "KEEP_SCREEN_ON" in block or bool(number and int(number[1], 16) & 0x80)
    raise LookupError("the app has no window")


def status_bar():
    """The clock and the icons on top have to be seen: dark ones on a light page, light ones on a dark page."""
    for theme, dark_icons in (("Light", True), ("Dark", False), ("Light", True)):
        w.choose_design("Classic")
        tap(theme, scrolls=2)
        time.sleep(1.5)
        raw = subprocess.run(["adb", "exec-out", "screencap"], capture_output=True).stdout
        # All that is above the first word of the app. How high the bar is depends on the camera in the screen
        high = min(n.b[1] for n in nodes() if n.pkg == PKG and n.label and n.b[3] > n.b[1])
        across, down = int.from_bytes(raw[:4], "little"), int.from_bytes(raw[4:8], "little")
        strip = raw[len(raw) - across * down * 4:][:across * high * 4]
        light = [sum(strip[i:i + 3]) // 3 for i in range(0, len(strip), 8)]
        page = sorted(light)[len(light) // 2]
        dark, bright = sum(x < page - 110 for x in light), sum(x > page + 110 for x in light)
        fits = (page > 150 and dark > 60 and dark > bright) if dark_icons else (page < 100 and bright > 60 and bright > dark)
        check(f"{theme}: the icons of the status bar fit", fits, f"page {page}, dark dots {dark}, light dots {bright}")


def pixel(x, y):
    raw = subprocess.run(["adb", "exec-out", "screencap"], capture_output=True).stdout
    wide, high = int.from_bytes(raw[:4], "little"), int.from_bytes(raw[4:8], "little")
    at = len(raw) - wide * high * 4 + (y * wide + x) * 4
    return tuple(raw[at:at + 3])


def every_colour():
    """Every ready colour in both designs, light and dark. The colour is read from the screen."""
    try:
        for design in ("Classic", "Blocks"):
            for theme in ("Light", "Dark"):
                w.choose_design(design)
                tap(theme, scrolls=3)
                got, grounds = {}, []
                for name in ("Blue", "Teal", "Green", "Amber", "Orange", "Pink", "Purple", "Grey"):
                    n = find(name)
                    for _ in range(4):
                        if n:
                            break
                        w.scroll(False)
                        n = find(name)
                    tap_node(n)
                    ns = nodes()
                    chosen = find(theme, ns)
                    # The part of the switch for light and dark that is chosen has the app's colour
                    left = min((x for x in ns if x.b[0] <= chosen.b[0] and x.b[2] >= chosen.b[2] and x.b[1] <= chosen.b[1]
                                and x.b[3] >= chosen.b[3] and x.clickable), key=lambda x: (x.b[2] - x.b[0]) * (x.b[3] - x.b[1]), default=chosen)
                    got[name] = pixel(left.b[0] + (left.b[2] - left.b[0]) // 4, left.b[1] + 12)
                    grounds.append(sum(pixel(6, w.SIZE[1] // 2)) / 3)
                w.shot(f"96_{design}_{theme}")
                print("  colours", design, theme, got, "background", [round(x) for x in grounds])
                check(f"colours: all eight differ in {design}, {theme.lower()}", len(set(got.values())) == 8, str(got))
                check(f"colours: {design} is really {theme.lower()}", all((x > 150) == (theme == "Light") for x in grounds), str(grounds)[:200])
                start()
                t = screen(f"96_{design}_{theme}_home")
                check(f"colours: Home shows in {design}, {theme.lower()}", "New Split" in t, str(t)[:200])
    finally:
        w.choose_design("Classic")
        tap("Light", scrolls=3)
    w.crashed("colours")


def leave_the_result(name, page):
    """The cross on top of a result. When a touch changes nothing, the log says what was over it, and it's touched once more."""
    left = w.tap_away("Close", page)
    check(f"{name}: its way back leads to Home", left and find("New Split") is not None and find("Recent") is not None, str(texts())[:200])


def a_split_with_second_thoughts():
    """Back from the last look keeps the choices, and Start twice makes one job."""
    w.new_copy("twice.mkv")
    start()
    tap("New Split")
    w.pick_file("AA_In", "twice.mkv")
    wait("How to split", 25)
    time.sleep(2)
    plus = find("More parts") or find("One more part") or find("Increase")
    tap("Also keep each part under", scrolls=2)
    if plus:
        tap_node(plus)
    looks = []
    for turn in (1, 2):
        tap("Start split", contains=True, scrolls=4)
        wait("Ready to split", 10)
        looks.append([x for x in screen(f"97_last_look_{turn}") if x])
        if turn == 1:
            tap("Back", last=True)
            time.sleep(1)
    how = next((x for x in looks[0] if x.startswith("Into ")), "")
    check("split: going back from the last look keeps the choices", looks[0] == looks[1] and how and "or more" not in how, f"{looks[0]} {looks[1]}"[:400])
    x, y = find("Start").xy
    # One after the other, like a finger. Two at the same moment are one broken touch, which a phone may drop
    shell(f"input tap {x} {y}; input tap {x} {y}")
    time.sleep(2)
    if find("Ready to split"):
        w.why_nothing_opened(find("Start"))
    end = w.wait_job([w.SPLIT_DONE, "failed", "Error"], 90)
    check("split: it finishes after Start was tapped twice", end == w.SPLIT_DONE, str(end))
    leave_the_result("split result", "Split done")
    tap("Jobs")
    ns = nodes()
    rows = {n.b[1] for n in ns if n.text.startswith("twice")}
    screen("97_one_job")
    check("split: Start tapped twice makes one job", len(rows) == 1, f"{len(rows)} rows")
    folders = {os.path.dirname(p) for p in w.parts_of("twice")}
    check("split: Start tapped twice makes the parts once", len(folders) == 1, str(folders))


def several_videos_start_with_both():
    start()
    tap("New Split")
    w.pick_files("AA_In", ["My.Show.S01E01.1080p.WEB-DL.x264.mkv", "defaults.mkv"])
    wait("Same for all", 25)
    t = screen("98_several", scrolls=3)
    check("several videos: they start by number and under a size", "Also keep each part under" in t and any("Largest part" in x for x in t), str(t)[:400])


def smooth_folders():
    shell(f"mkdir -p {w.DEV}/empty {w.OUT}/other")
    start()
    tap("Smooth seeking")
    tap("Add folder")
    w.picker_root("AA_In")
    w.picker_open("AA_In", "empty")
    w.use_this_folder()
    ok = wait("There are no videos in this folder.", 20) is not None
    screen("99_empty_folder")
    check("smooth seeking: a folder without videos says so", ok, str(texts())[:300])
    for turn in ("other", "AA_Out"):
        start()
        tap("Smooth seeking")
        tap("Add videos")
        w.picker_root("AA_In")
        w.picker_open("AA_In")
        w.pick_in_list(["busy.mkv"])
        wait("Start 1 video", 60)
        tap("Save to", scrolls=3)
        w.picker_root("AA_Out")
        w.picker_open(*(("AA_Out", "other") if turn == "other" else ("AA_Out",)))
        w.use_this_folder()
        t = texts()
        check(f"smooth seeking: the folder '{turn}' is shown by its name", any(x.startswith(turn + " ·") for x in t), str(t)[:400])
        start()
        tap("Settings")
        t = screen(f"99_folder_{turn}", scrolls=2)
        check(f"smooth seeking: the folder '{turn}' is remembered", any(x == turn or x.endswith("/" + turn) for x in t), str(t)[:400])


def rename_in_subfolders():
    shell(f"mkdir -p {w.DEV}/deep/inner")
    adb("push", f"{w.WORK}/s.srt", f"{w.DEV}/deep/inner/One.Movie.2021.1080p.BluRay.x264.mkv")
    start()
    tap("Settings")
    tap("Rename videos", 3, scrolls=6)
    tap("Pick a folder")
    w.picker_root("AA_In")
    w.picker_open("AA_In", "deep")
    w.use_this_folder()
    time.sleep(2)
    t = screen("99_rename_without_subfolders")
    check("rename: without subfolders the video in one isn't found", "No videos found" in t, str(t)[:300])
    tap("Include subfolders")
    time.sleep(3)
    t = screen("99_rename_with_subfolders", scrolls=1)
    check("rename: with subfolders it is found", "One Movie (2021).mkv" in t, str(t)[:300])


def screen_stays_on():
    def switch():
        start()
        tap("Settings")
        tap("Keep screen on while working", 3, scrolls=4)
    switch()
    try:
        start()
        check("keep screen on: not without a job", not keeps_the_screen_on(), "")
        w.start_smooth("busy.mkv")
        time.sleep(3)
        check("keep screen on: while a job runs", keeps_the_screen_on(), "")
        w.open_job("busy")
        tap("Cancel job", scrolls=2)
        w.wait_status("busy", ("CANCELLED",), 20)
        time.sleep(1)
        check("keep screen on: no longer after the job", not keeps_the_screen_on(), "")
    finally:
        switch()
    start()
    w.start_smooth("busy.mkv")
    time.sleep(3)
    check("keep screen on: a job alone doesn't do it when the switch is off", not keeps_the_screen_on(), "")
    w.open_job("busy")
    tap("Cancel job", scrolls=2)
    w.wait_status("busy", ("CANCELLED",), 20)


def battery_limits():
    start()
    tap("Settings")
    tap("Run without battery limits", 3, scrolls=4)
    time.sleep(2)
    front = w.resumed()
    # Xiaomi puts its own battery page for the app in the place of Android's question
    check("battery limits: Android's own question opens, or the maker's battery page",
          "RequestIgnoreBatteryOptimizations" in front or (PKG not in front and "power" in front.lower()), front)
    w.back()
    check("battery limits: without a yes nothing changes", PKG not in shell("dumpsys deviceidle whitelist"), "")


# ---- the run -------------------------------------------------------------------------

STEPS = (
    w.first_run, w.settings_and_sub_screens, status_bar, every_colour,
    notification_with_percent, the_percent_of_every_kind_of_job,
    w.split_structural, w.merge_structural, w.byte_split_and_merge, w.split_without_subtitles, w.split_several,
    several_videos_start_with_both, a_split_with_second_thoughts, w.split_a_long_name, w.failed_job_and_retry,
    w.several_jobs_at_once, jobs_go_on_after_closing,
    w.default_tracks, w.default_tracks_without_room, w.rename_videos, rename_in_subfolders,
    w.smooth_seeking, smooth_folders, screen_stays_on, battery_limits,
    w.open_from_another_app, an_opened_video_opens_once, w.the_blocks_design,
)


def choose_phone(model):
    """Only the phone that was named, also when others are connected."""
    global IS_EMULATOR
    lines = [x.split()[0] for x in adb("devices").splitlines()[1:] if x.strip().endswith("device")]
    fits = []
    for serial in lines:
        os.environ["ANDROID_SERIAL"] = serial
        if model in ("any", shell("getprop ro.product.model").strip()):
            fits.append(serial)
    if len(fits) != 1:
        sys.exit(f"STOPPED: {len(fits)} connected devices are {model}, and it has to be one")
    os.environ["ANDROID_SERIAL"] = fits[0]
    IS_EMULATOR = "sdk" in shell("getprop ro.product.model").lower()


def restore():
    if os.path.exists(SAVED):
        with open(SAVED, encoding="utf-8") as f:
            for space, name, value in json.load(f):
                shell(f"settings delete {space} {name}" if value == "null" else f"settings put {space} {name} {value}")
                now = shell(f"settings get {space} {name}").strip()
                print(f"  {name}: {now}" + ("" if now == value else f", and it was {value}"))
        os.remove(SAVED)
    if shell(f"ls {MARKER} 2>/dev/null").strip() == MARKER:
        shell(f"rm -rf {' '.join(OWN_FOLDERS)}")
        shell("content call --uri content://media --method scan_volume --arg external_primary")
    print("  the test's folders are gone:", not shell(f"ls -d {' '.join(OWN_FOLDERS)} 2>/dev/null").strip())
    shell(f"am force-stop {PKG}")
    shell(f"pm clear {PKG}")
    shell("input keyevent 3")


def main():
    for stream in (sys.stdout, sys.stderr):
        stream.reconfigure(encoding="utf-8", errors="replace")
    if "--make-samples" in sys.argv:
        return make_samples()
    choose_phone(sys.argv[sys.argv.index("--model") + 1])
    if "--restore" in sys.argv:
        return restore()
    if f"package:{PKG}" not in shell(f"pm list packages {PKG}").split():
        sys.exit("STOPPED: the test app is not installed")
    if shell(f"ls -d {' '.join(OWN_FOLDERS)} 2>/dev/null").strip() and shell(f"ls {MARKER} 2>/dev/null").strip() != MARKER:
        sys.exit(f"STOPPED: {w.DEV} or {w.OUT} is on the phone already, and this test didn't make it")
    if "Awake" not in shell("dumpsys power | grep mWakefulness=") or "isKeyguardShowing=true" in shell("dumpsys window | grep -i isKeyguardShowing"):
        sys.exit("STOPPED: the phone has to be awake and unlocked")
    with open(FACTS, encoding="utf-8") as f:
        facts_of_samples.update(json.load(f))
    w.probe = probe
    w.longest_gap = lambda path: known(path)["gap"] if known(path) else Facts(path).longest_gap()
    w.names_of = lambda path: [tuple(x) for x in known(path)["names"]] if known(path) else Facts(path).names()
    w.default_rows = lambda path: Facts(path).default_rows()
    size = re.findall(r"(\d+)x(\d+)", shell("wm size"))[-1]
    w.SIZE = int(size[0]), int(size[1])
    w.looked_for_crashes = shell("date '+%m-%d %H:%M:%S.000'").strip()
    print("Android", shell("getprop ro.build.version.release").strip(), "screen", w.SIZE, "app", PKG)
    if not os.path.exists(SAVED):
        with open(SAVED, "w", encoding="utf-8") as f:
            json.dump([(space, name, shell(f"settings get {space} {name}").strip()) for space, name, _ in SETTINGS], f)
    wanted = os.environ.get("STEPS", "").split()
    try:
        for space, name, value in SETTINGS:
            shell(f"settings put {space} {name} {value}")
        push_samples()
        for f in STEPS:
            if wanted and f is not w.first_run and f.__name__ not in wanted:
                continue
            if f is not w.first_run and not w.results_ok("library opens after the folder is chosen"):
                check(f.__name__ + ": walk completes", False, "the library could not be reached")
                continue
            print(f"\nSTEP {f.__name__}", flush=True)
            t0 = time.time()
            try:
                f()
            except Exception as e:
                w.shot("error_" + f.__name__)
                check(f.__name__ + ": walk completes", False, repr(e)[:700])
                if not isinstance(e, LookupError):
                    traceback.print_exc(file=sys.stdout)
                w.crashed(f.__name__)
            print(f"STEP {f.__name__} took {time.time() - t0:.0f}s", flush=True)
    finally:
        restore()
    bad = [r for r in w.results if not r[1]]
    lines = [f"SUMMARY {len(w.results) - len(bad)} passed, {len(bad)} failed, {len(unseen)} not seen"]
    lines += [f"FAIL {n} : {d}" for n, _, d in bad] + [f"NOT SEEN {n} : {d}" for n, d in unseen]
    with open("report.txt", "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")
    print("\n" + "\n".join(lines))
    for n, ok, d in w.results:
        if ok:
            print(f"  PASS {n} : {d}")


if __name__ == "__main__":
    main()

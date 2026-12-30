# Video Splitter: how to use it

Home starts everything. Jobs lists what is running, waiting and done. Settings holds the rest. The same guides are in
the app, under **Settings**, **How to use**.

![Home](screenshots/home.png)

On the first start a short tour shows what the app does and lets you choose how it looks. **Skip** closes it. Then the app
asks for the folder to save in.

The names below are those of the first design, Classic. In the second one, Blocks, some buttons have a shorter name.

---

## 1. Split a video

![Split](screenshots/split.png)

1. On Home, tap **Split** and pick a video.
2. Choose the largest size of a part, or how many parts you want. The page shows where the cuts will be. A cut always
   lands on a point where the picture can start, so nothing is encoded again.
3. Check the name and the folder, then tap the button at the bottom. A short list shows everything once more.

**Leave out audio or subtitles.** All tracks are kept. Tap the tracks to untick the ones you don't need. Keep at least
one. Your original video stays as it is.

**Several videos.** Pick more than one. They get the same settings and are split one after the other. If one fails, the
others still finish.

**Exact copy.** Cuts the file at a size you type, in MB or GB. The parts can't be played on their own, but merged again
they give the same file, byte for byte.

**After a stop.** If the app was closed or the phone restarted, open the split in **Jobs** and tap **Resume**. The
finished parts are kept.

**Several jobs at once.** In **Jobs**, press and hold a job, then tap the others, or use the menu and **Select jobs**. **Cancel**
stops the selected ones that run or wait, **Delete** takes the others off the list. Both ask first, and your videos stay.

---

## 2. Merge parts

![Merge](screenshots/merge.png)

1. On Home, tap **Merge** and pick the parts of one video.
2. Check the order. Drag a part, or use its menu to move it up or down. **Sort by name** puts them in order.
3. Tap **Next**, choose a name and a folder, and start. A part that doesn't fit the others is marked before you start.

---

## 3. Default tracks

![Default tracks](screenshots/default_tracks.png)

Chooses which audio and which subtitles start by themselves in MKV files, without making new files.

1. On Home, tap **Default tracks**. Pick files, or a folder with all the folders inside it.
2. Tap a file and choose its audio and subtitles.
3. To give similar files the same choice, tap **Use for similar files**. Then apply the changes.

---

## 4. Rename videos

![Rename](screenshots/rename.png)

1. On Home, tap **Rename**. Pick videos or a folder.
2. Look at the new names. The old one stands crossed out below. Tap the pencil to type your own.
3. Untick what should stay, then tap **Rename**.

---

## 5. Cleanup rules

![Cleanup rules](screenshots/cleanup_rules.png)

Rules take site names, resolution and other words out of file names.

1. In **Settings**, open **Cleanup rules**.
2. Type a name under **Try it** to see what comes out, and which rule did what.
3. Switch rules off, change them, or add your own. Patterns are regular expressions. The menu saves the rules to a file
   and loads them on another phone.

---

## 6. Smooth seeking

![Smooth seeking](screenshots/smooth.png)

Some videos have a jump point only every 10 or 20 seconds, so a player is slow when you jump in them. This makes a new
copy with a jump point every second. The picture is encoded again by your phone, which takes time and loses a little
quality. Sound and subtitles are copied, and your original video stays as it is.

1. On Home, tap **Smooth seeking**, then **Add videos** or **Add folder**.
2. The app looks at each video. The ones that need it are ticked. The ones that can't be done say why.
3. Choose how big the new picture may be, check the folder, and start.
4. You can open another app meanwhile. A small window with the progress stays on the screen. Leave it open: without it, the
   phone slows the work down after some minutes. To open the app again, tap the window, then the button with the arrows.

Good to know:

- The new video is an MKV file and has "(smooth)" in its name.
- A long video takes long: on a Galaxy S21 FE a 2-hour film needs a little over an hour in 1080p and about 3.5 hours in
  4K. Keep the phone on its charger.
- HDR, 10-bit, Dolby Vision, 3D and interlaced videos can't be done yet.

---

## 7. Settings and updates

![Settings](screenshots/settings.png)

**Design** has two choices, Classic and Blocks. **Colour** has eight ready colours, and the last dot mixes your own. **Light
or dark** is chosen apart from both. **App icon** has two drawings, which follow your design and colour. The icon changes
after you leave the app. **Check for updates** shows what is
new in a version, and checks the file before it is installed. **Diagnostic logs** stay on the phone for 7 days. Share one
when something went wrong. At the end are the developer's GitHub page and the other apps.

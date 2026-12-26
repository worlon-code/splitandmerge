# Video Splitter & Merger - Usage Guide

This guide provides detailed instructions on how to use all the major features of the **Video Splitter & Merger** application.

---

## 1. Library / Home Screen

The Library screen displays your execution history. Tap on the floating action buttons to start a new flow, or select any job card to view its status.

![Library Screen Home](screenshots/S2_library_phone.png)

### Key Actions
1. **Split Video**: Split files by size cap or part quantity.
2. **Merge Video Parts**: Rejoin parts without re-encoding.
3. **Set Default Tracks**: Reconfigure default/forced streams on MKVs.
4. **Rename Videos (Batch)**: Clean video titles in batch.
5. **Smooth Seeking**: Make a copy in which a player can jump anywhere at once.

---

## 2. Splitting Video Files

Configure size caps in GB or specify part quantities. Segment positions are pre-calculated to ensure they align to Keyframe boundaries, maintaining compatibility and preventing visual corruption.

![Split Config Screen](screenshots/S5_split_config_phone.png)

### Steps
1. Select a video from the system file picker.
2. Check the file details and tap **Configure Split**.
3. Choose **Parts**, **Size Cap** or **Both**, an output name and an output folder.
4. Tap **Continue** to see the split settings once more.
5. Tap **Start Lossless Split**. The parts are written to the output folder, and your original video stays as it is.

### Leave out audio or subtitles
In step 3, tap **Choose** under **Audio and Subtitles** and untick the tracks you don't need. They are left out of the parts, and your original video stays as it is. Keep at least one track.

### Split several videos
Pick more than one video in step 1. The same settings are used for all of them, and they are split one after the other. If one fails, the others still finish.

### Carry on after a stop
If the app is closed or the phone restarts in the middle of a split, open the split in the library and tap **Resume**. The parts that were finished are kept, and only the rest is made.

---

## 3. Merging Video Parts

Merge multiple video parts in order. Use the arrows on a row to move it up or down before joining.

![Merge Order Screen](screenshots/S10_merge_order.png)

### Steps
1. Tap the **Merge** action on the Home Screen.
2. Pick video files from the picker.
3. Tap the up and down arrows on a row to change the order.
4. Tap **Continue** to set the output filename and directory.
5. Tap **Start Merge** to join the parts.

---

## 4. Set Default Tracks

Configure default and forced audio/subtitle flags inside Matroska files in batch without re-encoding.

![Set Default Tracks List](screenshots/S12_set_default_tracks_list.png)
![Track Editor Screen](screenshots/S12_set_default_tracks_editor.png)

### Steps
1. Tap the **Set Default Tracks** flow on the Home Screen.
2. Pick a single MKV file or scan an entire folder recursively.
3. Tap on a file row to open the **Track Editor**.
4. Select your preferred default audio stream, subtitle stream, and forced flag.
5. Tap **Confirm** to save your preferences.
6. Use **Apply to all similar files** to match similar files (by language or position) to the seed preferences automatically.
7. Click **Apply Changes** to write to files.

---

## 5. Batch Rename Videos

Scan folders and clean video titles in batch in place.

![Rename Videos Preview](screenshots/S14_rename_preview.png)
![Rename Videos Results](screenshots/S14_rename_results.png)

### Steps
1. Tap **Rename Videos** from settings or the library screen.
2. Pick video files or scan a folder.
3. Review the preview list showing the "Before" (crossed out) and "After" (green highlights) names.
4. Add new regex patterns or toggle active patterns to refine cleaning.
5. Tap **Rename** to apply names on disk.

---

## 6. Title Cleanup Patterns

Define and configure regex rules to strip out garbage tags, links, and text from video titles.

![Title Cleanup Patterns](screenshots/S15a_cleanup_patterns_phone.png)

### Steps
1. Navigate to **Settings** -> **Title Cleanup Patterns**.
2. Toggle checkboxes to enable/disable specific rules.
3. Test your rules instantly using the sample input text field at the bottom.
4. Use the backup/restore actions to export or import your patterns to/from a JSON file.

---

## 7. App Update Check

Get notified when a new release is available, with support for automatic SHA-256 integrity verification before installation.

![Update Available Screen](screenshots/S17_update_available.png)

### Steps
1. Open **Settings**.
2. Tap **Check for updates**.
3. If an update is available, review the changelog and tap **Download & Install**.

---

## 8. Smooth Seeking

Some videos have a jump point only every 10 or 20 seconds, so a player is slow when you jump in them. This section makes a new copy with a jump point every second. The picture is encoded again by your phone, which takes time and loses a little quality. The sound and the subtitles are copied, and your original video stays as it is.

### Steps
1. Tap **Smooth seeking** on the Home Screen.
2. Tap **Pick videos** for one or more videos of any format, or **Pick a folder** for all videos in it.
3. The app looks at each video. The ones that need it are ticked. You can tick the ones that are smooth already, and the ones that can't be done say why.
4. Choose how big the new picture may be: **Smaller**, **Same size** or **Better**.
5. Choose the output folder and tap **Start**. The videos are done one after the other, and the library shows the time that is left.

### Good to know
- The new video is an MKV file and has "(smooth)" in its name.
- A long video takes long: on a Galaxy S21 FE a 2-hour film needs a little over an hour in 1080p and about 3.5 hours in 4K. Keep the phone on its charger.
- HDR, 10-bit, Dolby Vision, 3D and interlaced videos can't be done yet.

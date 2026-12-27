# Samsung lab: what to do, step by step

> The rounds described here were done on 26 Dec 2026 with older test apps. To repeat one, take the newest test app, named in `2026-12-26-handover.md`, section 6.

Book a **Galaxy S25 or S26 for 1 hour** (4 credits). Do the tablet afterwards, a **Galaxy Tab for 30 minutes** (2 credits). Use Chrome on your Windows PC, and pick a lab site close to you, because a far one makes the upload slow.

## Before you press Start

1. Open the run page of the test app on GitHub, signed in. Under **Artifacts**, download **test-app-branch**.
2. Unzip it. The `.apk` file inside is the app.

## On the phone (about 50 minutes)

1. **Install:** in the lab window open **Applications** and drag the `.apk` onto it.
2. **Start the trial:** open **Smooth trial** and tap **Run the trial**. It takes a while. Leave it open until it says FINISHED, then take pictures of the whole list of results.
3. **Make a video:** in the same app tap **Make a test video**. It is about 1 GB and lands in Download, in the folder "Splitter test". A clock in its corner and a beep every second make a bad join easy to notice.
4. **Split by parts:** in the main app, split it into 4 parts. When the app asks for a folder, pick "Splitter test", because Android doesn't allow Download itself. Play each part.
5. **Split by size:** split it again with a limit of 300 MB. Play each part.
6. **Merge:** put the 4 parts back together and play it around 1:00, 2:00 and 3:00. The clock should run on and the beeps should stay even.
7. **Byte-exact:** split and merge it with Byte-exact on. The merged video should play, and the first video should still be there.
8. **Default tracks:** on one of the split parts, not the first video, make English the default sound. Play it. The English tone is the higher one.
9. **Resume:** start a split, close the app from the recent apps while it runs, open the job and tap **Resume**.

## On the tablet (about 15 minutes)

1. Install the app the same way and make a test video.
2. Turn the tablet on its side. Open Split and go through all steps, then look at the Library.

## Afterwards

- Send me the pictures of the results, and a line on anything that looked or sounded wrong.
- Delete the app from the lab phone before the time ends.

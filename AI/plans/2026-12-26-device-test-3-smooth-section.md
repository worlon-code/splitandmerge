# Try the Smooth Seeking section

For the phone first, then the tablet. The new test app has the section itself, not only the trial.

## Put it on

1. Open https://github.com/worlon-code/splitandmerge/actions/runs/51963426624 in a browser where you are signed in to GitHub.
2. Under **Artifacts**, tap **test-app-branch**. It downloads a zip file with the app in it.
3. Remove the old test app first. Android doesn't take the new one over it, because each test app has its own key. Your normal app stays.
4. Open the zip in Files, then the app in it, and install it.

## One video

1. Open the test app and choose an output folder when it asks.
2. Tap **Smooth seeking**, then **Pick videos**, and pick `4K wrong frame rate.mkv`.
3. It should say *Needs it* with a gap of many seconds. Tap **Start 1 video**.
4. When it is finished, the page tells the longest jump. It should be about 1 second.

## Several videos

1. Tap **Smooth seeking**, then **Pick videos**, and pick two or three of your own videos, of different kinds if you have them (mkv, mp4). Short ones are quicker.
2. Look at what it says about each: *Needs it*, *Already smooth* or *Left out* with the reason.
3. Tap **Start**. Turn the screen off for a few minutes while it works.
4. Open the new videos, which have "(smooth)" in their names, in your usual player and jump around. Check the sound, the subtitles and the languages too.

## One split and merge of a video from your camera

1. Tap **Split**, pick a video of a minute or more that you filmed yourself (an MP4), and split it into 3 parts.
2. Merge the parts back, and play the merged video over the two places where it was cut. The picture and the sound should go on without a jump.

## What to send back

- The longest jump of the 4K video, from its finished page.
- Any video that was *Left out* or that failed, and what the app said about it.
- Anything that looks or sounds wrong in a new video.

On the tablet, one short video is enough. Look at the section with the tablet upright and on its side.

#!/usr/bin/env python3
"""Makes the small test videos that have special colours, are in 3D, or come from a phone held upright.

    python3 scripts/ci/make_colour_samples.py app/src/androidTest/assets

They are test patterns of 6 seconds. Needs ffmpeg with libx264 and libx265. The Dolby Vision video is marked as
one and has a piece of extra data after each picture, as real ones do, but that data is made up: a TV could not
use it. It shows whether everything is copied, which is all that the app does with it.
"""
import os
import struct
import subprocess
import sys
import tempfile

SECONDS = "6"
PICTURE = ("-f", "lavfi", "-i", f"testsrc2=s=192x108:r=24:d={SECONDS}")
SOUND = ("-f", "lavfi", "-i", f"sine=440:d={SECONDS}")
TRACKS = ("-map", "0", "-map", "1", "-c:a", "aac", "-b:a", "32k")
COLOURS = ("-color_primaries", "bt2020", "-color_trc", "smpte2084", "-colorspace", "bt2020nc", "-color_range", "tv")
X265 = ("log-level=error:keyint=48:min-keyint=48:scenecut=0:hdr10=1:repeat-headers=1:colorprim=bt2020:transfer=smpte2084:"
        "colormatrix=bt2020nc:range=limited:max-cll=1000,400:"
        "master-display=G(13250,34500)B(7500,3000)R(34000,16000)WP(15635,16450)L(10000000,50)")
# The screen that the film was made on, and how bright its pictures get
LIGHT = [(b"mdcv", struct.pack(">8H2I", 13250, 34500, 7500, 3000, 34000, 16000, 15635, 16450, 10000000, 50)),
         (b"clli", struct.pack(">2H", 1000, 400))]
# Version 1.0, profile 8, level 1, with extra data, without a second picture, and also playable as HDR10
DOLBY = [(b"dvvC", bytes([1, 0]) + struct.pack(">H", 8 << 9 | 1 << 3 | 1 << 2 | 1) + bytes([1 << 4]) + bytes(19))]


def ff(*args):
    subprocess.run(["ffmpeg", "-v", "error", "-y", *args], check=True)


def boxes_to(data, start, end, path):
    """Where the MP4 boxes on the way to the last one of `path` start."""
    while start < end:
        size, kind = struct.unpack(">I4s", data[start:start + 8])
        if kind == path[0]:
            if len(path) == 1:
                return [start]
            rest = boxes_to(data, start + 8 + {b"stsd": 8, b"hvc1": 78}.get(kind, 0), start + size, path[1:])
            if rest:
                return [start] + rest
        start += size
    return None


def add_boxes(source, target, boxes):
    """Adds boxes to the description of the picture. FFmpeg can't write them for a copied one."""
    with open(source, "rb") as f:
        data = bytearray(f.read())
    # The places of the pictures in the file only stay right when the description comes after them
    assert data.find(b"mdat") < data.find(b"moov")
    way = boxes_to(data, 0, len(data), [b"moov", b"trak", b"mdia", b"minf", b"stbl", b"stsd", b"hvc1"])
    new = b"".join(struct.pack(">I4s", 8 + len(value), kind) + value for kind, value in boxes)
    end = way[-1] + struct.unpack(">I", data[way[-1]:way[-1] + 4])[0]
    data[end:end] = new
    for box in way:
        data[box:box + 4] = struct.pack(">I", struct.unpack(">I", data[box:box + 4])[0] + len(new))
    with open(target, "wb") as f:
        f.write(data)


def add_extra_data(source, target):
    """Puts a unit of type 62 after each picture of a raw HEVC video. Dolby Vision keeps its data in those."""
    with open(source, "rb") as f:
        data = f.read()
    starts = [i for i in range(len(data) - 2) if data[i:i + 3] == b"\0\0\1"]
    out, pictures = bytearray(), 0
    for start, end in zip(starts, starts[1:] + [len(data)]):
        unit = data[start + 3:end]
        if end != len(data) and unit.endswith(b"\0"):
            unit = unit[:-1]  # It belongs to the start of the next unit
        out += b"\0\0\0\1" + unit
        if unit[0] >> 1 & 63 < 32:
            out += b"\0\0\0\1" + bytes([62 << 1, 1, 0x19]) + b"made up %04d" % pictures + b"\x80"
            pictures += 1
    with open(target, "wb") as f:
        f.write(out)


def main(folder):
    with tempfile.TemporaryDirectory() as tmp:
        ff(*PICTURE, *SOUND, *TRACKS, "-pix_fmt", "yuv420p10le", "-c:v", "libx265", "-crf", "34", "-x265-params", X265 + ":bframes=3",
           *COLOURS, "-tag:v", "hvc1", f"{tmp}/plain.mp4")
        add_boxes(f"{tmp}/plain.mp4", f"{tmp}/hdr10.mp4", LIGHT)
        ff("-i", f"{tmp}/hdr10.mp4", "-map", "0", "-c", "copy", os.path.join(folder, "fixture_hdr10.mkv"))

        # A raw video has no times, so its pictures have to be stored in the order they are shown in
        ff(*PICTURE, "-pix_fmt", "yuv420p10le", "-c:v", "libx265", "-crf", "34", "-x265-params", X265 + ":bframes=0", f"{tmp}/raw.hevc")
        add_extra_data(f"{tmp}/raw.hevc", f"{tmp}/dolby.hevc")
        ff("-r", "24", "-i", f"{tmp}/dolby.hevc", *SOUND, *TRACKS, "-c:v", "copy", *COLOURS, "-tag:v", "hvc1", f"{tmp}/dolby.mp4")
        add_boxes(f"{tmp}/dolby.mp4", os.path.join(folder, "fixture_dolby_vision.mp4"), LIGHT + DOLBY)

        ff(*PICTURE, *SOUND, *TRACKS, "-pix_fmt", "yuv420p", "-c:v", "libx264", "-crf", "36", "-g", "48",
           "-metadata:s:v", "stereo_mode=left_right", os.path.join(folder, "fixture_3d.mkv"))

        # Red above blue, something that moves on the left, and a note to turn it by a quarter
        ff("-f", "lavfi", "-i", f"color=red:s=320x90:r=24:d={SECONDS}", *SOUND, "-f", "lavfi", "-i", f"testsrc2=s=96x64:r=24:d={SECONDS}",
           "-filter_complex", "[0]pad=320:180:0:0:blue[p];[p][2]overlay=0:58[v]", "-map", "[v]", "-map", "1", "-pix_fmt", "yuv420p", "-c:v", "libx264", "-crf", "30", "-g", "48", "-c:a", "aac", "-b:a", "32k", f"{tmp}/lying.mp4")
        ff("-display_rotation", "90", "-i", f"{tmp}/lying.mp4", "-map", "0", "-c", "copy", os.path.join(folder, "fixture_upright.mp4"))


if __name__ == "__main__":
    main(sys.argv[1])

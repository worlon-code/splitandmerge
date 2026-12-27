"""Reads what the walkthrough checks from an MKV file, for a computer without ffprobe. Only Python is needed."""
import mmap

VIDEO, AUDIO, SUBTITLE = 1, 2, 17
KINDS = {VIDEO: "video", AUDIO: "audio", SUBTITLE: "subtitle"}
SEGMENT, INFO, TRACKS, CLUSTER, ATTACHMENTS = 0x18538067, 0x1549A966, 0x1654AE6B, 0x1F43B675, 0x1941A469


def number(data, at, keep_mark):
    """A number whose first byte tells its length, and the place after it."""
    first = data[at]
    length = 9 - first.bit_length()
    value = int.from_bytes(data[at:at + length], "big")
    return (value if keep_mark else value & ((1 << 7 * length) - 1)), at + length, length


def children(data, at, end):
    """Every element between two places, as its id, where it starts and where it ends."""
    while at < end:
        name, at, _ = number(data, at, True)
        size, at, length = number(data, at, False)
        stop = end if size == (1 << 7 * length) - 1 else min(end, at + size)
        yield name, at, stop
        at = stop


def whole(data, a, b):
    return int.from_bytes(data[a:b], "big")


def real(data, a, b):
    import struct
    return struct.unpack(">f" if b - a == 4 else ">d", data[a:b])[0]


def words(data, a, b):
    return data[a:b].split(b"\0")[0].decode("utf-8", "replace")


class Facts:
    def __init__(self, path):
        self.tracks, self.fonts, self.seconds, self.frames, self.keys = [], [], 0.0, 0, []
        scale, length, picture, keys = 1_000_000, 0.0, None, []
        with open(path, "rb") as f, mmap.mmap(f.fileno(), 0, access=mmap.ACCESS_READ) as data:
            for name, a, b in children(data, 0, len(data)):
                if name != SEGMENT:
                    continue
                for part, a1, b1 in children(data, a, b):
                    if part == INFO:
                        for x, c, d in children(data, a1, b1):
                            if x == 0x2AD7B1:
                                scale = whole(data, c, d)
                            elif x == 0x4489:
                                length = real(data, c, d)
                    elif part == TRACKS:
                        self.tracks += [self.track(data, c, d) for x, c, d in children(data, a1, b1) if x == 0xAE]
                        picture = next((t["number"] for t in self.tracks if t["kind"] == "video"), None)
                    elif part == ATTACHMENTS:
                        for x, c, d in children(data, a1, b1):
                            if x == 0x61A7:
                                self.fonts.append(next((words(data, e, g) for y, e, g in children(data, c, d) if y == 0x466E), ""))
                    elif part == CLUSTER:
                        start = 0
                        for x, c, d in children(data, a1, b1):
                            if x == 0xE7:
                                start = whole(data, c, d)
                            elif x == 0xA3:
                                self.block(data, c, picture, start, keys, None)
                            elif x == 0xA0:
                                inner = list(children(data, c, d))
                                depends = any(y == 0xFB for y, _, _ in inner)
                                for y, e, _ in inner:
                                    if y == 0xA1:
                                        self.block(data, e, picture, start, keys, not depends)
        self.seconds = length * scale / 1e9
        self.keys = sorted(k * scale / 1e9 for k in keys)

    def block(self, data, at, picture, start, keys, is_key):
        track, at, _ = number(data, at, False)
        if track != picture:
            return
        self.frames += 1
        if is_key if is_key is not None else data[at + 2] & 0x80:
            keys.append(start + int.from_bytes(data[at:at + 2], "big", signed=True))

    @staticmethod
    def track(data, a, b):
        t = {"number": 0, "kind": "other", "language": "eng", "title": None, "default": 1}
        for x, c, d in children(data, a, b):
            if x == 0xD7:
                t["number"] = whole(data, c, d)
            elif x == 0x83:
                t["kind"] = KINDS.get(whole(data, c, d), "other")
            elif x == 0x22B59C:
                t["language"] = words(data, c, d)
            elif x == 0x536E:
                t["title"] = words(data, c, d)
            elif x == 0x88:
                t["default"] = whole(data, c, d)
        if t["language"] == "und":
            t["language"] = None
        return t

    def probe(self):
        """The kinds of the tracks, the length in seconds and the number of pictures."""
        return [t["kind"] for t in self.tracks] + ["attachment"] * len(self.fonts), self.seconds, self.frames

    def longest_gap(self):
        """Seconds between the two keyframes that are furthest apart."""
        return max((b - a for a, b in zip(self.keys, self.keys[1:])), default=self.seconds)

    def names(self):
        """Kind, language and name of each track, and the names of the fonts."""
        return [(t["kind"], t["language"], t["title"], None) for t in self.tracks] + [("attachment", None, None, f) for f in self.fonts]

    def default_rows(self):
        return [",".join((t["kind"], str(t["default"]), t["language"] or "")).rstrip(",") for t in self.tracks]

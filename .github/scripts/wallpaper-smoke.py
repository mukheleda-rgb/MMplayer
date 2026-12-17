"""Smoke the bundled wallpapers from the optimized standard package's Settings."""
import re
import struct
import subprocess
import time
import xml.etree.ElementTree as ET

PACKAGE = "com.mmplayer.music"
ACTIVITY = f"{PACKAGE}/com.mmplayer.music.MainActivity"
DONE = "تم"
SETTINGS = "الإعدادات"
WALLPAPERS = "الخلفيات والمؤثرات"
HEADING = "الخلفيات المدمجة"
BLUE = "أزرق"
WAVES = "أمواج"
ARCS = "أقواس"
PINK = "وردي"
OTHER = "استخدم إعدادات الخلفيات الأخرى"
PLAYLISTS = "قوائمي"


def adb(*args):
    return subprocess.check_output(["adb", *map(str, args)], text=True, timeout=20)


def wait_for(*labels):
    for _ in range(10):
        try:
            adb("shell", "uiautomator", "dump", "/sdcard/mm-wallpaper-window.xml")
            tree = ET.fromstring(adb("shell", "cat", "/sdcard/mm-wallpaper-window.xml"))
            nodes = {}
            for node in tree.iter("node"):
                values = set((node.get("text"), node.get("content-desc"))) & set(labels)
                for value in values:
                    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.attrib["bounds"]))
                    if x2 > x1 and y2 > y1:
                        nodes[value] = ((x1 + x2) // 2, (y1 + y2) // 2)
            if len(nodes) == len(labels):
                return nodes
        except (ET.ParseError, subprocess.SubprocessError):
            pass
        time.sleep(1)
    raise AssertionError(f"Missing wallpaper UI nodes: {labels}")


def tap(label):
    adb("shell", "input", "tap", *wait_for(label)[label])


def start():
    assert "Status: ok" in adb("shell", "am", "start", "-W", "-n", ACTIVITY)


def form():
    tap(SETTINGS)
    tap(WALLPAPERS)
    wait_for(HEADING, BLUE, WAVES, ARCS)


def close_to_playlists():
    tap(DONE)
    tap(PLAYLISTS)


def pixels():
    # Android raw screenshot begins with width, height, format and optional color space.
    time.sleep(.55)
    raw = subprocess.check_output(["adb", "exec-out", "screencap"], timeout=20)
    width, height, fmt = struct.unpack_from("<III", raw)
    assert fmt in (1, 2), f"Unexpected raw screen format {fmt}"
    offset = len(raw) - width * height * 4
    assert offset in (12, 16)
    return [
        tuple(raw[pos:pos + 3])
        for x in (.14, .39, .62, .85)
        for y in (.43, .54, .63, .73)
        for pos in [offset + 4 * (int(height * y) * width + int(width * x))]
    ]


def distance(image_a, image_b):
    return sum(abs(a - b) for x, y in zip(image_a, image_b) for a, b in zip(x, y))


start()
tap(PLAYLISTS)
blue_default = pixels()
assert sum(b - r for r, _, b in blue_default) > 160, "Default should be visibly blue"
form()
tap(PINK)
close_to_playlists()
assert distance(blue_default, pixels()) > 120, "Hue didn't change the rendered wallpaper"
form()
tap(ARCS)
close_to_playlists()
arcs_pixels = pixels()
assert distance(blue_default, arcs_pixels) > 180, "Picking a different bundled asset didn't change display"
adb("shell", "am", "force-stop", PACKAGE)
start()
tap(PLAYLISTS)
assert distance(arcs_pixels, pixels()) < 80, "Bundled wallpaper/filter did not survive restart"
form()
tap(OTHER)
close_to_playlists()
flat = pixels()
assert distance(flat, arcs_pixels) > 120, "Match previous appearance option has no visible effect"
adb("shell", "am", "force-stop", PACKAGE)
start()
tap(PLAYLISTS)
assert distance(flat, pixels()) < 80, "Opt-out did not survive restart"
print("Default blue, hue rendering, selecting stock wallpaper, opt-out, and restart passed")

"""Smoke-test the installed video tabs Preview from its launcher using uiautomator."""
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PACKAGE = "com.mmplayer.music.preview.toolbar"
ACTIVITY = PACKAGE + "/com.mmplayer.music.MainActivity"


def adb(*args):
    return subprocess.check_output(["adb", *map(str, args)], text=True, timeout=25)


def snapshot():
    adb("shell", "uiautomator", "dump", "/sdcard/mm-tabs-window.xml")
    return ET.fromstring(adb("shell", "cat", "/sdcard/mm-tabs-window.xml"))


def matches(node, value):
    return value in (node.get("text"), node.get("content-desc"))


def wait_for(*values):
    for _ in range(14):
        try:
            doc = snapshot()
            if all(any(matches(n, v) for n in doc.iter("node")) for v in values):
                return doc
        except (ET.ParseError, subprocess.SubprocessError):
            pass
        time.sleep(1)
    raise AssertionError("Missing " + repr(values))


def center(node):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    return (x1 + x2) // 2, (y1 + y2) // 2


def target(doc, text):
    return max((center(n) for n in doc.iter("node") if matches(n, text)), key=lambda pt: pt[1])


def tap(doc, value):
    adb("shell", "input", "tap", *target(doc, value))


def swipe_towards(doc, current_key, next_key):
    cur_x, _ = target(doc, current_key)
    next_x, _ = target(doc, next_key)
    left, right = (840, 240) if next_x > cur_x else (240, 840)
    adb("shell", "input", "swipe", left, 1020, right, 1020, 350)


assert "Status: ok" in adb("shell", "am", "start", "-W", "-n", ACTIVITY)
doc = wait_for("الفيديو", "الإعدادات", "قوائمي")
Path("nav-style-screenshots").mkdir(exist_ok=True)
with Path("nav-style-screenshots/ocean-home.png").open("wb") as out:
    subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=out, check=True, timeout=25)
tap(doc, "قوائمي")
doc = wait_for("قوائم التشغيل", "الفيديو")
swipe_towards(doc, "قوائمي", "الفيديو")
doc = wait_for("Mira Video", "فتح ملف", "تحرير ملف")
time.sleep(.35)
with Path("nav-style-screenshots/ocean-video.png").open("wb") as out:
    subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=out, check=True, timeout=25)
tap(doc, "الإعدادات")
doc = wait_for("ترتيب التبويبات")
tap(doc, "ترتيب التبويبات")
doc = wait_for("اسحب الفيديو", "اسحب قوائمي", "تم")
x, y = target(doc, "اسحب الفيديو")
_, destination_y = target(doc, "اسحب قوائمي")
assert destination_y < y, "Video should initially be below Playlists"
adb("shell", "input", "swipe", x, y, x, destination_y - 12, 650)
doc = wait_for("اسحب الفيديو", "اسحب قوائمي", "تم")
assert target(doc, "اسحب الفيديو")[1] < target(doc, "اسحب قوائمي")[1], "Drop did not reorder the settings rows"
tap(doc, "تم")
doc = wait_for("ترتيب التبويبات", "الفيديو", "قوائمي", "القرآن")
video_x, _ = target(doc, "الفيديو")
assert min(target(doc, "القرآن")[0], target(doc, "قوائمي")[0]) < video_x < max(
    target(doc, "القرآن")[0], target(doc, "قوائمي")[0]
)
adb("shell", "am", "force-stop", PACKAGE)
assert "Status: ok" in adb("shell", "am", "start", "-W", "-n", ACTIVITY)
doc = wait_for("قوائمي", "القرآن", "الفيديو")
assert target(doc, "الفيديو")[0] == video_x, "Video order did not survive restart"
tap(doc, "الفيديو")
wait_for("Mira Video", "فتح ملف", "تحرير ملف")
print("Preview startup, horizontal swipe to Video, icon actions, tab order and restart passed")


def fixture_card():
    for _ in range(12):
        doc = wait_for("Mira Video")
        for node in doc.iter("node"):
            if "MMplayer-QA.mp4" in node.get("text", ""):
                return center(node)
        time.sleep(1)
    raise AssertionError("Synthetic MediaStore video is not visible")


search = "بحث في الفيديوهات"
second_row = ("عرض قائمة", "الترتيب: الأحدث", "المجلدات: الكل", "تحديث",
              "تحديد الفيديوهات", "المفضلة وقوائم الفيديو")
doc = wait_for("Mira Video", "فتح ملف", "تحرير ملف", search, *second_row)
row_y = target(doc, "تحديث")[1]
assert all(abs(target(doc, control)[1] - row_y) < 12 for control in second_row), "Video controls split across rows"
first_y = target(doc, "فتح ملف")[1]
search_y = target(doc, search)[1]
assert abs(first_y - target(doc, "تحرير ملف")[1]) < 12
assert abs(first_y - search_y) < (row_y - first_y) / 2, "Search is not next to the file controls"
assert first_y < row_y
tap(doc, search)
miss = "ZZToolbarSmokeMiss"
adb("shell", "input", "text", miss)
wait_for("لا توجد فيديوهات مطابقة")
adb("shell", "input", "keyevent", *([67] * len(miss)))
if "mInputShown=true" in adb("shell", "dumpsys", "input_method"):
    adb("shell", "input", "keyevent", 4)
print("Toolbar row alignment and search filtering passed")

x, y = fixture_card()
adb("shell", "input", "swipe", x, y, x, y, 850)
doc = wait_for("تحديد هذا الفيديو", "تشغيل الفيديو")
tap(doc, "تحديد هذا الفيديو")
doc = wait_for("1 محدد", "إلغاء التحديد")
tap(doc, "إلغاء التحديد")
doc = wait_for("تحديد الفيديوهات", "عرض قائمة")
tap(doc, "عرض قائمة")
doc = wait_for("عرض بطاقات", "تحديد الفيديوهات")
tap(doc, "تحديد الفيديوهات")
wait_for("إلغاء التحديد")
adb("shell", "input", "tap", *fixture_card())
wait_for("1 محدد")
print("Video long-press, select command, and both grid and list selection passed")

# Play an indexed local video, then verify the Home link and shelves use actual history.
doc = wait_for("إلغاء التحديد")
tap(doc, "إلغاء التحديد")
adb("shell", "input", "tap", *fixture_card())
for _ in range(12):
    if re.search(r"(?im)^.*resumedActivity[^\n]*VideoActivity", adb("shell", "dumpsys", "activity", "activities")):
        break
    time.sleep(1)
else:
    raise AssertionError("VideoActivity did not open")
# Save a timestamp in the actual video player, then use the saved row to seek.
bookmark = "العلامات الزمنية"
doc = wait_for(bookmark)
tap(doc, bookmark)
doc = wait_for("إضافة علامة", "لا توجد علامات لهذا المقطع.")
tap(doc, "إضافة علامة")
doc = wait_for("علامة جديدة", "اسم العلامة", "حفظ")
tap(doc, "اسم العلامة")
adb("shell", "input", "text", "SceneQA")
doc = wait_for("حفظ")
tap(doc, "حفظ")
doc = wait_for("الانتقال إلى SceneQA", "حذف العلامة")
tap(doc, "الانتقال إلى SceneQA")
wait_for(bookmark)
print("Video timestamp bookmark creation and jump action passed")
time.sleep(3)
adb("shell", "input", "keyevent", 4)
doc = wait_for("Mira Video", "الرئيسية")
tap(doc, "الرئيسية")
doc = wait_for("مكتبة الفيديو")
tap(doc, "مكتبة الفيديو")
doc = wait_for("Mira Video", "المفضلة وقوائم الفيديو", "الرئيسية")
tap(doc, "الرئيسية")
wait_for("مكتبة الفيديو")

def find_home_shelf(label):
    for _ in range(14):
        doc = snapshot()
        if any(matches(n, label) for n in doc.iter("node")):
            return doc
        adb("shell", "input", "swipe", 540, 1420, 540, 630, 430)
    raise AssertionError("Home video shelf not found: " + label)

doc = find_home_shelf("آخر الفيديوهات المشغّلة")
if not any(matches(n, "الفيديوهات المضافة حديثاً") for n in doc.iter("node")):
    find_home_shelf("الفيديوهات المضافة حديثاً")
popular = "الفيديوهات الأكثر تشغيلًا"
doc = find_home_shelf(popular)
y = target(doc, popular)[1]
links = [center(n) for n in doc.iter("node") if matches(n, "عرض الكل")]
assert links
x, y = min(links, key=lambda pt: abs(pt[1] - y))
adb("shell", "input", "tap", x, y)
wait_for("Mira Video", popular)
fixture_card()
print("Home video link, local playback history, recently added and most-played shelf routing passed")

# A short reverse swipe must restore the header while the library is still scrolled.
for start in range(0, 48, 6):
    paths = ' '.join(f"/storage/emulated/0/Movies/MiraSmoke/ScrollQA-{i:02}.mp4" for i in range(start, start + 6))
    adb("shell", f'for f in {paths}; do cp /sdcard/Movies/MiraSmoke/MMplayer-QA.mp4 "$f" && ' +
        'content call --uri content://media --method scan_file --arg "$f" >/dev/null || exit 1; done')
doc = wait_for("المفضلة وقوائم الفيديو")
tap(doc, "المفضلة وقوائم الفيديو")
doc = wait_for("كل الفيديوهات")
tap(doc, "كل الفيديوهات")
doc = wait_for("الترتيب: الأحدث")
tap(doc, "الترتيب: الأحدث")
doc = wait_for("الاسم")
tap(doc, "الاسم")

def onscreen(doc, text):
    return any(matches(n, text) and (b := list(map(int, re.findall(r"\d+", n.get("bounds", "")))))
               and b[0] < b[2] and b[1] < b[3] for n in doc.iter("node"))

def assert_collapsing_header(layout_command):
    doc = wait_for("Mira Video", "فتح ملف", "تحديث", layout_command)
    # Sort changes keep the same anchored row; move to the beginning explicitly.
    for _ in range(12):
        if onscreen(doc, "ScrollQA-00.mp4"):
            break
        adb("shell", "input", "swipe", 525, 650, 525, 1500, 300)
        doc = snapshot()
    assert onscreen(doc, "ScrollQA-00.mp4"), "The first synthetic row was not visible after seeking to the top"
    for _ in range(3):
        adb("shell", "input", "swipe", 525, 1470, 525, 435, 480)
    hidden = snapshot()
    for control in ("Mira Video", "تحديث", "فتح ملف", "تحرير ملف", search):
        assert not onscreen(hidden, control), f"{layout_command}: {control} stayed visible"
    assert not onscreen(hidden, "ScrollQA-00.mp4"), "The library did not move beyond its first item"
    adb("shell", "input", "swipe", 525, 770, 525, 1065, 415)
    partial = snapshot()
    assert onscreen(partial, "تحديث"), f"{layout_command}: a short reverse swipe did not reveal commands"
    adb("shell", "input", "swipe", 525, 770, 525, 1120, 430)
    revealed = wait_for("Mira Video", "فتح ملف", "تحرير ملف", "تحديث", search, layout_command)
    assert not onscreen(revealed, "ScrollQA-00.mp4"), "The reveal required scrolling back to the top"
    return revealed

doc = assert_collapsing_header("عرض بطاقات")
tap(doc, "عرض بطاقات")
assert_collapsing_header("عرض قائمة")
print("Video header collapses and reappears mid-library in both list and grid")

# Complete playback, then open the local series shelf from Home, not the collections menu.
episodes = ("Mira Show 1x2.mp4", "Mira Show S01E10.mp4", "Mira Show S02E02.mp4")
for name in episodes:
    dst = "/storage/emulated/0/Movies/MiraSmoke/" + name
    adb("shell", f'cp /sdcard/Movies/MiraSmoke/MMplayer-QA.mp4 "{dst}" && ' +
        f'content call --uri content://media --method scan_file --arg "{dst}" >/dev/null')
doc = wait_for("الرئيسية", "الإعدادات")
tap(doc, "الرئيسية")
for _ in range(5):
    now = snapshot()
    if onscreen(now, "مكتبة الفيديو"):
        break
    adb("shell", "input", "swipe", 540, 680, 540, 1450, 365)
doc = find_home_shelf("المسلسلات")
if not onscreen(doc, "Mira Show"):
    adb("shell", "input", "swipe", 540, 1350, 540, 1120, 365)
    doc = wait_for("المسلسلات", "Mira Show")
assert onscreen(doc, "Mira Show"), "No series card in Home"
series_y = target(doc, "المسلسلات")[1]
links = [center(n) for n in doc.iter("node") if matches(n, "عرض الكل")]
assert links
x, y = min(links, key=lambda pt: abs(pt[1] - series_y))
adb("shell", "input", "tap", x, y)
wait_for("Mira Video", "المسلسلات", *episodes)
print("Local episode detection, Home series shortcut, and the episode shelf passed")

doc = wait_for("الإعدادات")
tap(doc, "الإعدادات")
for _ in range(8):
    doc = snapshot()
    if onscreen(doc, "النسخ الاحتياطي المحلي"):
        break
    adb("shell", "input", "swipe", 540, 1440, 540, 690, 360)
else:
    raise AssertionError("Local backup not found in Settings")
tap(doc, "النسخ الاحتياطي المحلي")
wait_for("النسخ الاحتياطي المحلي", "تصدير نسخة محلية", "استيراد نسخة محلية")
print("Local backup export/import entry points are present")

# Create an audio fixture through MediaStore and confirm the full audio player exposes the same feature.
import tempfile
import wave
with tempfile.TemporaryDirectory() as folder:
    wav = Path(folder) / "MiraBookmarkQA.wav"
    with wave.open(str(wav), "wb") as clip:
        clip.setnchannels(1)
        clip.setsampwidth(2)
        clip.setframerate(8_000)
        clip.writeframes(b"\0" * 480_000)
    adb("shell", "mkdir", "-p", "/sdcard/Music/MiraSmoke")
    adb("push", wav, "/sdcard/Music/MiraSmoke/MiraBookmarkQA.wav")
adb("shell", "content", "call", "--uri", "content://media", "--method", "scan_file",
    "--arg", "/storage/emulated/0/Music/MiraSmoke/MiraBookmarkQA.wav")
adb("shell", "am", "force-stop", PACKAGE)
assert "Status: ok" in adb("shell", "am", "start", "-W", "-n", ACTIVITY)
doc = wait_for("الموسيقى")
tap(doc, "الموسيقى")
for _ in range(14):
    doc = snapshot()
    found = [n.get("text") for n in doc.iter("node") if n.get("text", "").startswith("MiraBookmarkQA")]
    if found:
        break
    time.sleep(1)
else:
    raise AssertionError("Audio fixture did not appear")
tap(doc, found[0])
time.sleep(.75)
doc = wait_for(found[0])
tap(doc, found[0])
wait_for("قيد التشغيل", bookmark)
print("Timestamp bookmarks are available in the full audio player")


# Streaming must inherit the user's regular Ocean Blue palette and expose icon
# actions by accessible name, not the old tall stack of text buttons.
tap(wait_for("البث إلى التلفاز"), "البث إلى التلفاز")
stream_actions = ("العودة للمشغل", "رجوع 10 ثوانٍ", "تشغيل", "إيقاف مؤقت", "تقديم 10 ثوانٍ", "إنهاء البث")
doc = wait_for("Google Cast / Chromecast", *stream_actions)
for label in stream_actions:
    assert any(n.get("content-desc") == label and not n.get("text") for n in doc.iter("node")), label
# Verify actual palette pixels on the native Compose streaming surface.
import struct
raw = subprocess.check_output(["adb", "exec-out", "screencap"], timeout=20)
width, height, fmt = struct.unpack_from("<III", raw)
assert fmt in (1, 2), fmt
offset = len(raw) - width * height * 4
assert offset in (12, 16)
from collections import Counter
sampled = Counter(tuple(raw[i:i+3]) for i in range(offset, len(raw), 4 * 8))
assert sampled[(8, 21, 34)] > 100, "Streaming background does not match Ocean Blue"
assert sampled[(20, 40, 58)] > 100, "Streaming cards do not match Ocean Blue"
# The send icon may initially be clipped by the vertical viewport. Target
# fresh bounds, then assert the inline form error using a fresh snapshot.
def stream_snapshot():
    for _ in range(5):
        try:
            adb("shell", "rm", "-f", "/sdcard/mm-tabs-window.xml")
            return snapshot()
        except (ET.ParseError, subprocess.SubprocessError):
            time.sleep(.5)
    raise AssertionError("No fresh streaming UI snapshot")

send_mira = "بث إلى MIRA TV"
def actionable_bounds(doc, label):
    parents = {child: parent for parent in doc.iter() for child in parent}
    for node in doc.iter("node"):
        if not matches(node, label):
            continue
        while node is not None:
            if node.get("clickable") == "true" and node.get("enabled") == "true":
                bounds = list(map(int, re.findall(r"\d+", node.get("bounds", ""))))
                if len(bounds) == 4:
                    return bounds
            node = parents.get(node)
    return None

for _ in range(6):
    doc = stream_snapshot()
    bounds = actionable_bounds(doc, send_mira)
    if bounds:
        x1, y1, x2, y2 = bounds
        # Emulator: 1080 x 1920; the Android navigation bar starts at y=1794.
        # Ensure the ENTIRE interactive icon area is above it.
        if 100 < y1 < y2 <= 1794 and x1 < x2:
            x, y = (x1 + x2) // 2, (y1 + y2) // 2
            break
    adb("shell", "input", "swipe", 540, 1450, 540, 700, 360)
else:
    raise AssertionError("MIRA pairing send icon not visible")
adb("shell", "input", "tap", x, y)
validation = "تحقق من عنوان التلفاز والمنفذ والرمز."
for _ in range(8):
    doc = stream_snapshot()
    if onscreen(doc, validation):
        break
    # The inline validation may be above the bottom fields after layout changes.
    adb("shell", "input", "swipe", 540, 850, 540, 1150, 360)
else:
    raise AssertionError("Invalid MIRA pairing was not validated")
# Start a synthetic local MIRA receiver on the emulator host. It exercises the
# real /load and /control HTTP protocol without requiring a physical TV.
import http.server
import json
import threading
received_commands = []
received_loads = []
class FakeMiraReceiver(http.server.BaseHTTPRequestHandler):
    def do_POST(self):
        data = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        if self.path == "/load" and data.get("pin") == "123456" and data.get("url", "").startswith("http://"):
            received_loads.append(data)
            reply = {"token": "notification-qa"}
        elif self.path == "/control" and data.get("token") == "notification-qa":
            received_commands.append(data.get("command"))
            reply = {"ok": True}
        else:
            self.send_error(400)
            return
        raw = json.dumps(reply).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(raw)))
        self.end_headers()
        self.wfile.write(raw)
    def log_message(self, *_):
        pass

receiver = http.server.ThreadingHTTPServer(("0.0.0.0", 8765), FakeMiraReceiver)
threading.Thread(target=receiver.serve_forever, daemon=True).start()
def ensure_visible(label):
    for _ in range(6):
        doc = stream_snapshot()
        if onscreen(doc, label):
            x, y = target(doc, label)
            if 100 < y < 1700:
                return doc
        adb("shell", "input", "swipe", 540, 1450, 540, 700, 360)
    raise AssertionError("Missing visible streaming field " + label)

def type_stream_field(label, value):
    doc = ensure_visible(label)
    tap(doc, label)
    adb("shell", "input", "text", value)
    if "mInputShown=true" in adb("shell", "dumpsys", "input_method"):
        adb("shell", "input", "keyevent", 4)

def wait_command(command):
    for _ in range(20):
        if command in received_commands:
            return
        time.sleep(.5)
    raise AssertionError("Remote control command not received: " + command)

try:
    type_stream_field("عنوان IP للتلفاز", "10.0.2.2")
    type_stream_field("رمز الاقتران", "123456")
    for _ in range(6):
        doc = stream_snapshot()
        bounds = actionable_bounds(doc, send_mira)
        if bounds:
            x1, y1, x2, y2 = bounds
            if 100 < y1 < y2 <= 1794:
                adb("shell", "input", "tap", (x1+x2)//2, (y1+y2)//2)
                break
        adb("shell", "input", "swipe", 540, 1450, 540, 700, 360)
    else:
        raise AssertionError("Cannot start notification test stream")
    for _ in range(30):
        if received_loads and "MIRA TV stream" in adb("shell", "dumpsys", "media_session"):
            break
        time.sleep(.5)
    else:
        raise AssertionError("Real /load or MIRA media session missing")
    notification = adb("shell", "dumpsys", "notification", "--noredact")
    assert "بث MIRA إلى التلفاز" in notification, "Foreground stream notification missing"
    # Leaving the Activity must not close the source; the OS media session
    # dispatches commands while the activity is no longer foreground.
    adb("shell", "input", "keyevent", 3)
    # Reproduce the reported 1–2 minute cutoff with the screen off.
    # This checks actual foreground session/control survival, not TV decoding.
    adb("shell", "input", "keyevent", 26)
    time.sleep(130)
    assert "MIRA TV stream" in adb("shell", "dumpsys", "media_session"), "Remote media session lost while screen off"
    adb("shell", "input", "keyevent", 26)
    adb("shell", "input", "keyevent", 82)
    # Prefer the actual visible SystemUI notification button. Some emulator
    # SystemUI variants show only the Quick Settings media carousel.
    clicked_notification = False
    for shade in ("expand-notifications", "expand-settings"):
        adb("shell", "cmd", "statusbar", shade)
        time.sleep(.8)
        doc = stream_snapshot()
        candidates = []
        for label in ("Pause", "إيقاف مؤقت", "Pause playback"):
            bounds = actionable_bounds(doc, label)
            if bounds:
                x1, y1, x2, y2 = bounds
                if x2 > x1 and 0 < y1 < y2 < 1794:
                    candidates.append(bounds)
        if len(candidates) == 1:
            Path("nav-style-screenshots").mkdir(exist_ok=True)
            Path("nav-style-screenshots/stream-notification.png").write_bytes(
                subprocess.check_output(["adb", "exec-out", "screencap", "-p"], timeout=20))
            x1, y1, x2, y2 = candidates[0]
            adb("shell", "input", "tap", (x1+x2)//2, (y1+y2)//2)
            for _ in range(10):
                if "pause" in received_commands:
                    clicked_notification = True
                    break
                time.sleep(.5)
            if clicked_notification:
                print("Actual SystemUI notification Pause button reached MIRA receiver")
                break
    adb("shell", "cmd", "statusbar", "collapse")
    if not clicked_notification:
        print("SystemUI Pause button not identifiable; verifying actual media-key dispatch instead")
        adb("shell", "cmd", "media_session", "dispatch", "pause")
    wait_command("pause")
    print("Foreground stream survived 130 seconds screen-off/background")
    # The global media keys must also reach the remote stream, even if Android
    # dispatches them to the earlier paused Media3 session.
    adb("shell", "cmd", "media_session", "dispatch", "play")
    wait_command("play")
    adb("shell", "cmd", "media_session", "dispatch", "rewind")
    wait_command("back")
    adb("shell", "cmd", "media_session", "dispatch", "fast-forward")
    wait_command("forward")
    adb("shell", "cmd", "media_session", "dispatch", "stop")
    wait_command("stop")
    print("Background MIRA notification/media-session controls reached the fake receiver over actual HTTP")
finally:
    receiver.shutdown()
    receiver.server_close()
print("Themed native streaming screen, accessible icon actions and MIRA pairing validation passed")

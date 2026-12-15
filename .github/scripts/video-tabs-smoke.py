"""Smoke-test the installed video tabs Preview from its launcher using uiautomator."""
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
tap(doc, "قوائمي")
doc = wait_for("قوائم التشغيل", "الفيديو")
swipe_towards(doc, "قوائمي", "الفيديو")
doc = wait_for("Mira Video", "فتح ملف", "تحرير ملف")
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

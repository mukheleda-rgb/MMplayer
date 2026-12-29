"""Verify local backup moves a playlist and favorite between independent packages.

The old package remains installed throughout. Only CI emulator fixtures are used.
"""
import json
import re
import subprocess
import time
import xml.etree.ElementTree as ET

OLD = "com.mmplayer.music"
STABLE = "com.mmplayer.music.stable"
BACKUP = "MMplayer-backup.json"
FIXTURE = "MMplayer-QA.mp4"
LIST = "MigrationQA"
VIDEO = "الفيديو"
SETTINGS = "الإعدادات"
COLLECTIONS = "المفضلة وقوائم الفيديو"


def adb(*args):
    return subprocess.check_output(["adb", *map(str, args)], text=True, timeout=25)


def snapshot():
    # Android may return success with a null root without overwriting a previous dump.
    # Remove stale snapshots so picker clicks cannot target the previous activity.
    for _ in range(4):
        try:
            adb("shell", "rm", "-f", "/sdcard/mm-migration-window.xml")
            adb("shell", "uiautomator", "dump", "/sdcard/mm-migration-window.xml")
            return ET.fromstring(adb("shell", "cat", "/sdcard/mm-migration-window.xml"))
        except (ET.ParseError, subprocess.SubprocessError):
            time.sleep(.5)
    raise AssertionError("No fresh migration UI snapshot")


def matches(node, label):
    return label in (node.get("text"), node.get("content-desc"))


def visible(doc, label):
    return any(matches(n, label) for n in doc.iter("node"))


def center(node):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    return (x1 + x2) // 2, (y1 + y2) // 2


def wait_for(*labels):
    for _ in range(14):
        try:
            doc = snapshot()
            if all(visible(doc, label) for label in labels):
                return doc
        except (ET.ParseError, subprocess.SubprocessError):
            pass
        time.sleep(.5)
    raise AssertionError("Missing migration UI nodes: " + repr(labels))


def tap(doc, label):
    x, y = max((center(n) for n in doc.iter("node") if matches(n, label)), key=lambda p: p[1])
    adb("shell", "input", "tap", x, y)


def open_backup_file():
    # DocumentsUI's visible title is not clickable; select its enabled
    # document item root, avoiding the corner preview button and any stale
    # filename in another activity. Wait for the confirmation in-app.
    confirmation = "دمج النسخة الاحتياطية؟"
    action = "استيراد ودمج"
    for _ in range(8):
        try:
            doc = snapshot()
        except (ET.ParseError, subprocess.SubprocessError):
            time.sleep(.5)
            continue
        if visible(doc, confirmation) and visible(doc, action):
            return doc
        items = [
            n for n in doc.iter("node")
            if n.get("resource-id", "").endswith(":id/item_root")
            and n.get("enabled") == "true" and n.get("clickable") == "true"
            and any(child.get("text") == BACKUP for child in n.iter("node"))
        ]
        if items:
            x, y = center(items[0])
            adb("shell", "input", "tap", x, y)
            time.sleep(1)
        else:
            time.sleep(.5)
    return wait_for(confirmation, action)


def start(pkg):
    adb("shell", "am", "force-stop", pkg)
    assert "Status: ok" in adb("shell", "am", "start", "-W", "-n",
                             f"{pkg}/com.mmplayer.music.MainActivity")


def backup_dialog():
    tap(wait_for(SETTINGS), SETTINGS)
    for _ in range(8):
        doc = snapshot()
        if visible(doc, "النسخ الاحتياطي المحلي"):
            tap(doc, "النسخ الاحتياطي المحلي")
            return wait_for("تصدير نسخة محلية", "استيراد نسخة محلية")
        adb("shell", "input", "swipe", 540, 1450, 540, 650, 360)
    raise AssertionError("Backup entry not found")


def downloads():
    # DocumentsUI remembers its last root; choose Downloads explicitly if needed.
    for _ in range(8):
        doc = snapshot()
        if visible(doc, "Downloads"):
            if visible(doc, "Save") or visible(doc, "SAVE") or visible(doc, BACKUP):
                return doc
            tap(doc, "Downloads")
            time.sleep(.5)
            continue
        for label in ("Show roots", "Open navigation drawer", "Open from", "Save to"):
            if visible(doc, label):
                tap(doc, label)
                break
        time.sleep(.5)
    return snapshot()


# Create real old-package data through the ordinary UI, not SharedPreferences injection.
start(OLD)
tap(wait_for(VIDEO), VIDEO)
doc = wait_for("Mira Video", "بحث في الفيديوهات", "تحديث")
tap(doc, "تحديث")
tap(wait_for("بحث في الفيديوهات"), "بحث في الفيديوهات")
adb("shell", "input", "text", "MMplayer-QA")
if "mInputShown=true" in adb("shell", "dumpsys", "input_method"):
    adb("shell", "input", "keyevent", 4)
doc = wait_for(FIXTURE)
x, y = max((center(n) for n in doc.iter("node") if matches(n, FIXTURE)), key=lambda p: p[1])
adb("shell", "input", "swipe", x, y, x, y, 850)
tap(wait_for("تحديد هذا الفيديو"), "تحديد هذا الفيديو")
tap(wait_for("إضافة إلى المفضلة"), "إضافة إلى المفضلة")
tap(wait_for("إضافة المحدد إلى قائمة"), "إضافة المحدد إلى قائمة")
tap(wait_for("اسم قائمة جديدة"), "اسم قائمة جديدة")
adb("shell", "input", "text", LIST)
tap(wait_for("إنشاء وإضافة"), "إنشاء وإضافة")
doc = backup_dialog()
tap(doc, "تصدير نسخة محلية")
downloads()
for _ in range(12):
    doc = snapshot()
    save = next((label for label in ("Save", "SAVE") if visible(doc, label)), None)
    if save:
        tap(doc, save)
        break
    time.sleep(.5)
else:
    raise AssertionError("Save button not visible in local document picker")
# Wait until the actual export has succeeded and read the SAF-created JSON.
for _ in range(12):
    try:
        raw = adb("shell", "cat", f"/sdcard/Download/{BACKUP}")
        data = json.loads(raw)
        break
    except (subprocess.SubprocessError, json.JSONDecodeError):
        time.sleep(.5)
else:
    raise AssertionError("Exported local backup was not found in Downloads")
indices = data["videoLists"][LIST]
assert len(indices) == 1
row = data["media"][indices[0]]
assert row["name"] == FIXTURE and row["favorite"] is True, row
print("OLD PACKAGE EXPORTED ACTUAL VIDEO PLAYLIST AND FAVORITE")

start(STABLE)
tap(backup_dialog(), "استيراد نسخة محلية")
downloads()
tap(open_backup_file(), "استيراد ودمج")
time.sleep(3)
doc = wait_for(VIDEO)
tap(doc, VIDEO)
tap(wait_for(COLLECTIONS), COLLECTIONS)
tap(wait_for(LIST), LIST)
wait_for(FIXTURE, LIST)
tap(wait_for(COLLECTIONS), COLLECTIONS)
tap(wait_for("الفيديوهات المفضلة"), "الفيديوهات المفضلة")
wait_for(FIXTURE)
assert "package:" in adb("shell", "pm", "path", OLD)
assert "package:" in adb("shell", "pm", "path", STABLE)
print("SIDE-BY-SIDE RESTORE PASSED: playlist and favorite, original package retained")

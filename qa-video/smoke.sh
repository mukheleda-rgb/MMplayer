#!/usr/bin/env bash
set -euxo pipefail
mkdir -p video-smoke
pkg=com.mmplayer.music
adb install -g app/build/outputs/apk/debug/app-debug.apk
adb shell "run-as $pkg mkdir -p files"
adb shell -T "run-as $pkg sh -c 'cat > files/checkpoint.mp4'" < qa-video/checkpoint.mp4
adb shell "run-as $pkg ls -l files/checkpoint.mp4"
open() {
  adb shell am start -W -n "$pkg/.VideoActivity" -a android.intent.action.VIEW -t video/mp4 -d "file:///data/user/0/$pkg/files/checkpoint.mp4"
}
snap() { adb exec-out screencap -p > "video-smoke/$1.png"; }
ui() { adb shell uiautomator dump /sdcard/video-ui.xml; adb exec-out cat /sdcard/video-ui.xml > "video-smoke/$1.xml"; }
close() { adb shell input keyevent KEYCODE_HOME; sleep 1; adb shell am force-stop "$pkg"; }
tap() {
  local coord
  coord="$(python3 -c 'import re,sys,xml.etree.ElementTree as X; labels=set(sys.argv[2:]); nodes=[n for n in X.parse(sys.argv[1]).iter("node") if labels & {n.get("content-desc"),n.get("text")}]; assert nodes,f"Missing {labels}"; a,b,c,d=map(int,re.findall(r"\d+",nodes[0].get("bounds"))); print((a+c)//2,(b+d)//2)' "video-smoke/$1.xml" "${@:2}")"
  adb shell input tap $coord
  sleep 1
}
trap 'adb logcat -d -t 500 >video-smoke/logcat.txt || true' EXIT
open
sleep 4
snap visible
ui visible
grep -Eq 'إيقاف مؤقت|Pause' video-smoke/visible.xml
adb shell input tap 540 940
sleep 1
snap hidden
ui hidden
if grep -Eq 'إيقاف مؤقت|Pause' video-smoke/hidden.xml; then exit 1; fi
adb shell input tap 540 940
sleep 1
snap shown-again
ui shown-again
grep -Eq 'إيقاف مؤقت|Pause' video-smoke/shown-again.xml
close
open
sleep 2
ui resume-dialog
grep -Eq 'استكمال الفيديو|Resume video' video-smoke/resume-dialog.xml
tap resume-dialog "استكمال" "Resume"
ui resumed
grep -Eq 'إيقاف مؤقت|Pause' video-smoke/resumed.xml
close
open
sleep 2
ui restart-dialog
grep -Eq 'استكمال الفيديو|Resume video' video-smoke/restart-dialog.xml
tap restart-dialog "البدء من جديد" "Start over"
ui restarted
grep -Eq 'إيقاف مؤقت|Pause' video-smoke/restarted.xml
tap restarted "تدوير تلقائي" "Auto rotate"
ui landscape-menu
tap landscape-menu "تثبيت أفقي" "Lock landscape"
adb shell am get-config | tee video-smoke/landscape-config.txt | grep -q -- '-land'
ui landscape
if grep -q 'Viewing full screen' video-smoke/landscape.xml; then
  tap landscape 'Got it'
  ui landscape
fi
tap landscape "حجم العرض: احتواء" "Display mode: Fit"
adb shell input tap 960 530
sleep 1
snap landscape-immersive
ui landscape-hidden
if grep -Eq 'إيقاف مؤقت|Pause' video-smoke/landscape-hidden.xml; then exit 1; fi
python3 -c 'import PIL' || python3 -m pip install --user --break-system-packages Pillow
python3 - <<'PY' | tee video-smoke/result.txt
from PIL import Image
from pathlib import Path
import re
root=Path('video-smoke')
def bounds(name):
    im=Image.open(root/(name+'.png')).convert('RGB')
    x=im.width//2
    ys=[]
    for y in range(im.height):
        r,g,b=im.getpixel((x,y))
        if r>110 and b>110 and g<55:
            ys.append(y)
    assert len(ys)>im.width//3,(name,len(ys))
    return min(ys),max(ys)
edges=[bounds(n) for n in ('visible','hidden','shown-again')]
print('Video vertical bounds (px), visible / hidden / shown:',edges)
assert all(max(a)-min(a)<=1 for a in zip(*edges)),edges
def seconds(label):
    s=(root/(label+'.xml')).read_text()
    match=re.search(r'(\d+):(\d+)\s*/\s*\d+:\d+',s)
    assert match,label
    m,sec=map(int,match.groups())
    return m*60+sec
resumed,restarted=seconds('resumed'),seconds('restarted')
print('Playback after Resume and Start over (s):',resumed,restarted)
assert resumed>=5 and restarted<5,(resumed,restarted)
im=Image.open(root/'landscape-immersive.png').convert('RGB')
w,h=im.size
assert w>h,im.size
edge_points=[(w//2,0),(w//2,h-1),(0,h//2),(w-1,h//2)]
edge_colors=[im.getpixel(point) for point in edge_points]
print('Landscape immersive edge colors:',edge_colors)
assert all(r>110 and b>110 and g<55 for r,g,b in edge_colors),edge_colors
PY

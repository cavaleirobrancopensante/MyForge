P=forge.app.myforge
U=https://github.com/cavaleirobrancopensante/MyForge/releases/download/android-latest
cp old.apk MyForge.apk; echo STEP published $(curl -sfL $U/version.txt)
adb shell getprop ro.build.version.release; adb shell wm size; adb shell "free -m | head -2"
adb install MyForge.apk; adb shell dumpsys package $P | grep -E 'versionName|versionCode'
n=0
shot() { n=$((n+1)); adb exec-out screencap -p > s.png; convert s.png -resize 360x -quality 50 s.jpg; base64 -w 4000 s.jpg | sed "s/^/@@${MODE:0:1}$(printf %02d $n)-$1@@/"; }
tap() { adb shell input tap $1 $2; }
O=/sdcard/Android/obb/$P/Forge
front() { for i in $(seq 60); do adb shell dumpsys window | grep -q "mCurrentFocus.*$P/forge.app.Main" && break; sleep 2; done; }
gone() { adb shell dumpsys window | grep mCurrentFocus; }
if [ $MODE != download ]; then
  curl -sfL -o a.zip $U/assets.zip; adb root; sleep 5; adb wait-for-device; adb push a.zip /data/local/tmp/ >/dev/null
  adb shell am start -n $P/forge.app.Launcher; front; sleep 15; adb shell am force-stop $P
  adb shell "cd $O && unzip -qo /data/local/tmp/a.zip && printf %s 2.0.17-SNAPSHOT-01.01-r3 > version.txt; rm /data/local/tmp/a.zip; ls"
fi
adb shell settings put global hide_error_dialogs 1; sleep 60; adb shell input keyevent HOME; sleep 10
adb logcat -c
adb shell am start -n $P/forge.app.Launcher
source ./steps.sh
adb shell pidof $P && echo ALIVE || echo DEAD
adb shell "ls -la /sdcard/Android/obb/$P/Forge /sdcard/Android/obb/$P/Forge/res | head -40; cat /sdcard/Android/obb/$P/Forge/version.txt"
adb shell dumpsys meminfo $P | grep -E 'TOTAL|Java Heap|Native Heap|Graphics' | head -8
adb logcat -d | grep -E 'AndroidRuntime|FATAL|lowmemory|lmkd|forge' | tail -60 | cut -c1-300

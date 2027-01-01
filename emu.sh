P=forge.app.myforge
U=https://github.com/cavaleirobrancopensante/MyForge/releases/download/android-latest
curl -sfL -o MyForge.apk $U/MyForge.apk
adb shell getprop ro.build.version.release; adb shell wm size; adb shell "free -m | head -2"
adb install MyForge.apk; adb shell dumpsys package $P | grep -E 'versionName|versionCode'
n=0
shot() { n=$((n+1)); adb exec-out screencap -p > s.png; convert s.png -resize 360x -quality 50 s.jpg; base64 -w 4000 s.jpg | sed "s/^/@@$(printf %02d $n)-$1@@/"; }
tap() { adb shell input tap $1 $2; }
adb logcat -c
adb shell am start -n $P/forge.app.Launcher
source ./steps.sh
adb shell pidof $P && echo ALIVE || echo DEAD
adb shell "ls -la /sdcard/Android/obb/$P/Forge /sdcard/Android/obb/$P/Forge/res | head -40; cat /sdcard/Android/obb/$P/Forge/version.txt"
adb shell dumpsys meminfo $P | grep -E 'TOTAL|Java Heap|Native Heap|Graphics' | head -8
adb logcat -d | grep -E 'AndroidRuntime|FATAL|lowmemory|lmkd|forge' | tail -60 | cut -c1-300

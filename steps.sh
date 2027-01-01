front; sleep 20; shot offer; sleep 15; shot offer2; tap 138 2244; sleep 25; shot getting; sleep 25; shot install; gone
adb shell dumpsys activity activities | grep -i 'packageinstaller' | head -3
adb shell ls -la /sdcard/Android/data/$P/files/Download

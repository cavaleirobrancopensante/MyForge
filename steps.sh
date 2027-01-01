sleep 45; tap 138 2244; T=$(date +%s)
for i in $(seq 110); do sleep 8; adb shell "test -s /sdcard/Android/obb/$P/Forge/version.txt" && break; done; echo "STEP files in place after $(( $(date +%s) - T )) s"; adb shell df -h /sdcard | tail -1; adb shell du -sh /sdcard/Android/obb/$P
sleep 5; shot done; sleep 25; shot after; sleep 30; shot after2; sleep 40; shot after3

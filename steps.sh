sleep 45; tap 138 2244; sleep 20; shot dl
for i in $(seq 40); do sleep 5; adb shell "test -d /sdcard/Android/obb/$P/Forge/res/adventure && test -s /sdcard/Android/obb/$P/Forge/version.txt" && break; done; echo "STEP files in place after $i"
sleep 30; shot after; sleep 40; shot after2; sleep 40; shot after3

front
if [ $MODE = download ]; then
  for i in $(seq 60); do adb shell "test -e $O/version.txt" && break; sleep 2; done; sleep 25; shot ask; gone
  tap 138 2244; T=$(date +%s)
  for i in $(seq 180); do sleep 10; adb shell "test -s $O/version.txt" && break; [ $((i % 30)) = 0 ] && shot wait$i; done
  echo "STEP files in place after $(( $(date +%s) - T )) s"; front; sleep 90; shot loaded; sleep 70; shot loaded2
else
  sleep 170; shot menu; tap 540 1884; sleep 40; shot adv; tap 540 310; sleep 12; shot new; tap 788 1925; sleep 60; shot world; sleep 20; shot world2; tap 540 2000; sleep 5; shot world3
fi

front
if [ $MODE = download ]; then
  for i in $(seq 40); do front; adb shell "test -e $O/version.txt" && break; sleep 2; done; sleep 15; gone; shot ask
  tap 138 2244; T=$(date +%s)
  for i in $(seq 100); do sleep 6; adb shell "test -s $O/version.txt" && break; [ $((i % 8)) = 1 ] && shot wait$i; done
  echo "STEP files in place after $(( $(date +%s) - T )) s"; gone; sleep 45; shot restart; sleep 100; shot loaded
else
  sleep 170; shot menu; tap 540 1884; sleep 40; shot adv; tap 540 310; sleep 12; shot new; tap 788 1925; sleep 60; shot world; sleep 20; shot world2; tap 540 2000; sleep 5; shot world3
fi

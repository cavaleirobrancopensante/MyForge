front
if [ $MODE = download ]; then
  for i in $(seq 60); do adb shell "test -e $O/version.txt" && break; sleep 2; done; sleep 25; shot ask; gone
  tap 138 2244; T=$(date +%s)
  for i in $(seq 180); do sleep 10; adb shell "test -s $O/version.txt" && break; [ $((i % 30)) = 0 ] && shot wait$i; done
  echo "STEP files in place after $(( $(date +%s) - T )) s"; front; sleep 60; shot loaded; sleep 60; shot loaded2
else
  sleep 100; tap 540 1884; sleep 45; shot start; sleep 15; shot start2; adb shell input tap 540 1000; sleep 10; shot poke
fi

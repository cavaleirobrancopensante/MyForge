#!/usr/bin/env bash
# Gets the newest MyForge web build and starts it. Codespaces runs this each time it opens.
cd "$(dirname "$0")/.." || exit 1
export MYFORGE_DATA="${MYFORGE_DATA:-$(dirname "$PWD")/myforge-data}"
# The folder beside the repository outlives a rebuild of the Codespace. Some images let only root make it
mkdir -p "$MYFORGE_DATA" 2>/dev/null || { sudo mkdir -p "$MYFORGE_DATA" && sudo chown "$(id -u):$(id -g)" "$MYFORGE_DATA"; }
LOG="$MYFORGE_DATA/play.log"
JAR="$MYFORGE_DATA/forge-web.jar"
PORT="${PORT:-8080}"

running() { curl -s -o /dev/null --max-time 3 "http://localhost:$PORT/myforge/saves"; }

if ! running; then
  # A change of yours in the Codespace stops the update rather than being lost
  echo "Checking for updates..."
  GIT_TERMINAL_PROMPT=0 timeout 60 git pull --ff-only --quiet < /dev/null || echo "Could not update the files, so the ones already here are used."
  repo="${GITHUB_REPOSITORY:-cavaleirobrancopensante/MyForge}"
  echo "Getting the newest build of the game..."
  url="https://github.com/$repo/releases/download/web-latest/forge-web.jar"
  if curl -fL --retry 3 --progress-bar -z "$JAR" -R -o "$JAR.new" "$url" && [ -s "$JAR.new" ]; then
    mv "$JAR.new" "$JAR"
  fi
  rm -f "$JAR.new"
  if [ ! -s "$JAR" ]; then
    echo "The game's build could not be downloaded from $url"
    exit 1
  fi
  : > "$LOG"
  setsid nohup node play/server.mjs >> "$LOG" 2>&1 < /dev/null &
fi
echo
echo "  MyForge opens in a new tab by itself. If it does not, open the link below."
echo "  Keep this tab open while you play."
echo
exec tail -n +1 -F "$LOG"

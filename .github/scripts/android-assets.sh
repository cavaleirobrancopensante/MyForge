#!/usr/bin/env bash
# Packs the game files that the Android app downloads, as the android-release-build profile does, into the given folder.
# Usage: android-assets.sh <version> <output folder>. The project must be built.
set -euo pipefail
version=$1
mkdir -p "$2"
out=$(cd "$2" && pwd)
root=$(cd "$(dirname "$0")/../.." && pwd)
stage=$(mktemp -d)
trap 'rm -rf "$stage"' EXIT

cp "$root/forge-gui-android/target/classes/assets/build.txt" "$out/build.txt"
rm -f "$out/cardsfolder.zip" "$out/assets.zip"
(cd "$root/forge-gui/res/cardsfolder" && zip -qr -1 -X "$out/cardsfolder.zip" . -x cardsfolder.zip)
mkdir -p "$stage/res/cardsfolder"
cp "$root/LICENSE" "$stage/LICENSE.txt"
tar -C "$root/forge-gui" --exclude=res/cardsfolder --exclude='*.xcf' -cf - res | tar -C "$stage" -xf -
cp "$out/build.txt" "$stage/res/build.txt"
cp "$out/cardsfolder.zip" "$stage/res/cardsfolder/cardsfolder.zip"
(cd "$stage" && zip -qr -1 -X "$out/assets.zip" .)
java -cp "$root/forge-gui/target/classes" forge.update.ManifestGenerator "$out/assets.manifest.gz" "$version" \
  "$out/assets.zip" "res/cardsfolder/cardsfolder.zip=$out/cardsfolder.zip"

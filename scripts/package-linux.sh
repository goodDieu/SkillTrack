#!/bin/sh
set -eu
repo_root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
staging="$repo_root/target/jpackage-input"
cleanup() {
  rm -rf "$staging"
}
trap cleanup EXIT

cd "$repo_root"
mvn clean package
mkdir -p dist
rm -rf "$staging"
mkdir -p "$staging"
cp target/skilltrack-1.0.0.jar "$staging/"
rm -f "dist/skilltrack_1.0.0_$(dpkg --print-architecture).deb"
jpackage --name SkillTrack --type deb --input "$staging" --main-jar skilltrack-1.0.0.jar \
  --main-class com.skilltrack.Main --app-version 1.0.0 --dest dist \
  --vendor "NIKIEMA ARSEN" --description "Learning journey journal" \
  --resource-dir scripts/linux-package-resources \
  --icon src/main/resources/logo.png \
  --java-options "--enable-native-access=ALL-UNNAMED"

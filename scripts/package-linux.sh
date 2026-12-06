#!/bin/sh
set -eu
repo_root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
staging="$repo_root/target/jpackage-input"
cleanup() {
  rm -rf "$staging"
}
trap cleanup EXIT

cd "$repo_root"
version=$(sed -n 's:^  <version>\(.*\)</version>$:\1:p' pom.xml | head -n 1)
if [ -z "$version" ]; then
  echo "Cannot read the project version from pom.xml" >&2
  exit 1
fi
mvn -B clean package
mkdir -p dist
rm -rf "$staging"
mkdir -p "$staging"
cp "target/skilltrack-$version.jar" "$staging/"
rm -f "dist/skilltrack_${version}_$(dpkg --print-architecture).deb"
jpackage --name SkillTrack --type deb --input "$staging" --main-jar "skilltrack-$version.jar" \
  --main-class com.skilltrack.Main --app-version "$version" --dest dist \
  --vendor "NIKIEMA ARSEN" --description "Offline encrypted desktop learning journal" \
  --resource-dir scripts/linux-package-resources \
  --icon src/main/resources/logo.png \
  --java-options "--enable-native-access=ALL-UNNAMED"

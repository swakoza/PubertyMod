#!/usr/bin/env bash
# Clean build of every jar: Fabric, NeoForge and Forge for every supported Minecraft version.
# Output: dist/release-<mod_version>/ (all jars), logs in dist/logs/. Needs JDK 25 in JAVA_HOME.
set -u
cd "$(dirname "$0")/.."
VERSION=$(grep '^mod_version=' gradle.properties | cut -d= -f2)
OUT="dist/release-${VERSION}"
LOGS="dist/logs"  # not build/: gradle clean deletes it
mkdir -p "$OUT" "$LOGS"
FAILED=()
for mc in 1.21.1 1.21.3 1.21.4 1.21.5 1.21.6 1.21.10 1.21.11 26.1 26.1.2 26.2 26.3; do
  echo "=== fabric $mc"
  if ./gradlew clean build copyVersionedJar -PtargetMinecraftVersion=$mc --console=plain > $LOGS/fabric-$mc.log 2>&1; then
    cp dist/$mc/Puberty-fabric-$mc-$VERSION.jar "$OUT/"
  else FAILED+=("fabric $mc"); fi
  for loader in neoforge forge; do
    echo "=== $loader $mc"
    if (cd platforms/$loader && ../../gradlew clean build copyJar -PtargetMinecraftVersion=$mc --console=plain > ../../$LOGS/$loader-$mc.log 2>&1); then
      cp dist/$loader-$mc/Puberty-$loader-$mc-$VERSION.jar "$OUT/"
    else FAILED+=("$loader $mc"); fi
  done
done
echo "Built: $(ls "$OUT" | wc -l) jars in $OUT"
if [ ${#FAILED[@]} -gt 0 ]; then echo "FAILED: ${FAILED[*]}"; exit 1; fi
echo ALLDONE

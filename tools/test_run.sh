#!/bin/sh
# Starts a test client: tools/test_run.sh <fabric|neoforge|forge> <minecraft version>
# Output goes to ../t-<loader>-<version>.log (next to this work copy).
loader=$1; mc=$2
export JAVA_HOME="C:/Program Files/Eclipse Adoptium/jdk-25.0.3.9-hotspot"
cd "$(dirname "$0")/.."
log="$(pwd)/../t-$loader-$mc.log"
case $loader in
  fabric) ./gradlew runClient -PtargetMinecraftVersion=$mc --console=plain > "$log" 2>&1 ;;
  neoforge) (cd platforms/neoforge && ../../gradlew runClient -PtargetMinecraftVersion=$mc --console=plain > "$log" 2>&1) ;;
  forge) (cd platforms/forge && ../../gradlew build copyJar -PtargetMinecraftVersion=$mc --console=plain > "$log" 2>&1) && \
         python platforms/forge/tools/run_forge_client.py $mc >> "$log" 2>&1 ;;
esac
echo "exit $?"

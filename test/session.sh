#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
: "${JAVA_HOME:?Wskaż JDK 17}"
PLATFORM="${PLATFORM:-${ANDROID_HOME:-}/platforms/android-36/android.jar}"
BUILD=$(ls -dt ../amtv/build/tmp.*/ | head -1)
CP="${BUILD}classes:${BUILD}webkit.jar:$PLATFORM"
mkdir -p "${BUILD}tests"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -sourcepath ../amtv/src -cp "$CP" -d "${BUILD}tests" \
    SessionTest.java SlidesTest.java LookupTest.java
"$JAVA_HOME/bin/java" -cp "${BUILD}tests:$CP" pl.dom.amtv.SessionTest
"$JAVA_HOME/bin/java" -cp "${BUILD}tests:$CP" pl.dom.amtv.SlidesTest
if [[ -n "${JSON_JAR:-}" ]]; then
    "$JAVA_HOME/bin/java" -cp "${BUILD}tests:$JSON_JAR:$CP" pl.dom.amtv.LookupTest --json
else
    "$JAVA_HOME/bin/java" -cp "${BUILD}tests:$CP" pl.dom.amtv.LookupTest
fi

#!/bin/sh
# Gradle wrapper script
GRADLE_OPTS="${GRADLE_OPTS:-""}"
exec "$(dirname "$0")/gradle/wrapper/gradle-wrapper.jar" "$@"

# Fallback if jar not present - download gradle
if ! command -v gradle &> /dev/null; then
    curl -L https://services.gradle.org/distributions/gradle-8.8-bin.zip -o /tmp/gradle.zip
    unzip /tmp/gradle.zip -d /tmp/gradle
    export PATH="/tmp/gradle/gradle-8.8/bin:$PATH"
fi
gradle "$@"

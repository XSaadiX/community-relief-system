#!/usr/bin/env sh
# Start ReliefHub on macOS or Linux. Needs Java 21 and Maven on the PATH.
cd "$(dirname "$0")" || exit 1
command -v java >/dev/null 2>&1 || { echo "Java was not found. Install Java 21 (for example from https://adoptium.net)."; exit 1; }
command -v mvn  >/dev/null 2>&1 || { echo "Maven was not found. Install it from https://maven.apache.org/download.cgi."; exit 1; }
exec mvn -q javafx:run

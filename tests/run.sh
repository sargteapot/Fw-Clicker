#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
kotlinc app/src/main/java/nz/co/fordwalls/fwclicker/Model.kt app/src/main/java/nz/co/fordwalls/fwclicker/EmergencyStop.kt app/src/main/java/nz/co/fordwalls/fwclicker/UpdateTrust.kt tests/ModelTests.kt -include-runtime -d "$tmp/model-tests.jar"
java -jar "$tmp/model-tests.jar"

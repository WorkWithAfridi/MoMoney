#!/usr/bin/env bash
# MoMoney verification gate: commonMain purity → shared + Android unit tests → debug APK.
# Device tests (Room on device, app smoke test) need an emulator: ./gradlew :androidApp:connectedDebugAndroidTest
# Usage: bash scripts/verify.sh [--quick]   (--quick skips the APK build)
set -euo pipefail
cd "$(dirname "$0")/.."

step() { printf '\n==> %s\n' "$1"; }

step "commonMain purity (no Android/JVM/Compose imports)"
COMMON=sharedLogic/src/commonMain
# androidx.room / androidx.sqlite / androidx.datastore are Kotlin Multiplatform artifacts (ADR-013).
if grep -rnE '^import (android\.|androidx\.|java\.|javax\.|dagger\.|org\.jetbrains\.compose\.)' "$COMMON" \
  | grep -vE ':import androidx\.(room|sqlite|datastore)\.'; then
  echo "FAIL: platform-specific import in commonMain" >&2
  exit 1
fi
if grep -rnE '\b(Double|Float)\b' "$COMMON/kotlin/com/workwithafridi/momoney/domain/trading"; then
  echo "WARN: Double/Float in domain/trading. Money must use BigDecimal (drawing-only exceptions must be justified)." >&2
fi
echo "OK"

summarize() {
  local results=$1
  if compgen -G "$results/*.xml" >/dev/null; then
    total=$(grep -ho 'tests="[0-9]*"' "$results"/*.xml | grep -o '[0-9]*' | awk '{s+=$1} END {print s+0}')
    failed=$(grep -ho 'failures="[0-9]*"' "$results"/*.xml | grep -o '[0-9]*' | awk '{s+=$1} END {print s+0}')
    echo "OK: $total tests, $failed failures ($results)"
  fi
}

step "Shared tests: commonTest on the Android host, commonTest + Room/DataStore on the JVM host"
./gradlew :sharedLogic:testAndroidHostTest :sharedLogic:jvmTest --console=plain -q
summarize sharedLogic/build/test-results/testAndroidHostTest
summarize sharedLogic/build/test-results/jvmTest

step "Android unit tests (:androidApp:testDebugUnitTest)"
./gradlew :androidApp:testDebugUnitTest --console=plain -q
summarize androidApp/build/test-results/testDebugUnitTest

if [[ "${1:-}" != "--quick" ]]; then
  step "Android debug build (:androidApp:assembleDebug)"
  ./gradlew :androidApp:assembleDebug --console=plain -q
  ls -lh androidApp/build/outputs/apk/debug/*.apk
fi

step "verify.sh PASSED"

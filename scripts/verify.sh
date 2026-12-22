#!/usr/bin/env bash
# MoMoney verification gate: commonMain purity → shared tests → debug APK.
# Usage: bash scripts/verify.sh [--quick]   (--quick skips the APK build)
set -euo pipefail
cd "$(dirname "$0")/.."

step() { printf '\n==> %s\n' "$1"; }

step "commonMain purity (no Android/JVM/Compose imports)"
COMMON=sharedLogic/src/commonMain
if grep -rnE '^import (android\.|androidx\.|java\.|javax\.|dagger\.|org\.jetbrains\.compose\.)' "$COMMON"; then
  echo "FAIL: platform-specific import in commonMain" >&2
  exit 1
fi
if grep -rnE '\b(Double|Float)\b' "$COMMON/kotlin/com/workwithafridi/momoney/domain/trading"; then
  echo "WARN: Double/Float in domain/trading. Money must use BigDecimal (drawing-only exceptions must be justified)." >&2
fi
echo "OK"

step "Shared tests (:sharedLogic:testAndroidHostTest)"
./gradlew :sharedLogic:testAndroidHostTest --console=plain -q

results=sharedLogic/build/test-results/testAndroidHostTest
if compgen -G "$results/*.xml" >/dev/null; then
  total=$(grep -ho 'tests="[0-9]*"' "$results"/*.xml | grep -o '[0-9]*' | awk '{s+=$1} END {print s+0}')
  failed=$(grep -ho 'failures="[0-9]*"' "$results"/*.xml | grep -o '[0-9]*' | awk '{s+=$1} END {print s+0}')
  echo "OK: $total tests, $failed failures"
fi

if [[ "${1:-}" != "--quick" ]]; then
  step "Android debug build (:androidApp:assembleDebug)"
  ./gradlew :androidApp:assembleDebug --console=plain -q
  ls -lh androidApp/build/outputs/apk/debug/*.apk
fi

step "verify.sh PASSED"

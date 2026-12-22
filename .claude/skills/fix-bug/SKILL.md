---
name: fix-bug
description: Workflow for diagnosing and fixing a MoMoney bug with a reproduce-first, regression-test, root-cause approach.
argument-hint: <bug description or symptom>
---

# Workflow: fix a bug

Bug: $ARGUMENTS

1. **Reproduce.**
   - Logic: write a failing `commonTest` (or Android unit test) that shows the symptom.
   - UI: reproduce on the emulator and capture a screenshot plus `uiautomator dump`, and check `adb logcat -b crash -d`.
   - If it cannot be reproduced, report what you tried before changing code.
2. **Locate the root cause.** Use the `testing-debugging-review` skill and its known traps.
   - Trace the data flow: UI state ← ViewModel ← use case ← repository.
   - Fix the cause where it originates, not with a UI-side patch over a wrong domain value.
3. **Fix minimally,** in the layer that owns the behavior. Reuse existing helpers.
4. **Check for siblings.** Grep for the same pattern elsewhere (e.g. other `toPlainString()` calls) and fix every instance.
5. **Verify:**
   - the regression test now passes;
   - `bash scripts/verify.sh` passes;
   - the original repro is re-run on the emulator for UI bugs.
6. **Record:** update the Known issues in `docs/agent/PROGRESS.md` (remove the fixed item, add newly found ones).
7. **Report:** cause, fix, test added, and verification results.

---
name: review-ui
description: Workflow for reviewing MoMoney Android UI quality on a running emulator, covering visual consistency, states, accessibility, responsiveness and honesty of financial data. Produces a findings list; fixes only if asked.
argument-hint: [screen or flow to review; default: all main flows]
---

# Workflow: UI review

Target: $ARGUMENTS (default: Market, Trade sheet, Portfolio, Activity, Profile/Settings).

1. **Build and install** with `./gradlew :androidApp:installDebug`, then launch. Load the sample portfolio from **Profile → Diagnostics** so lists are populated.
2. **Capture each target screen** into the session scratchpad and view the screenshots in:
   - the dark and light themes;
   - the default size, small (`wm size 720x1280`, `wm density 320`) and tablet sizes (reset after each change);
   - landscape, for sheets and input.
3. **Walk the states with the Diagnostics scenarios:** Live, Stale, Disconnected, Offline/no cache and Chart error. Also check an empty account (after Reset) and invalid trade input.
4. **Evaluate against `design-system` and `compose-ui`:**
   - **Tokens:** spacing rhythm, typography hierarchy, tabular numbers, alignment, no clipped or overlapping text.
   - **Color:** gains and losses use color **plus** a sign or icon; status colors follow `StatusTone`.
   - **States:** every data area has loading, empty, error and stale treatments; disabled trading is explained.
   - **Accessibility:** 48dp targets, content descriptions (check the UI dump), contrast, live regions.
   - **Honesty:** "Simulated / Demo feed" labels are visible, and stale timestamps are shown.
   - **Navigation:** back-stack correctness and no loops; tab state is preserved.
5. **Report** findings ordered by severity, each with:
   - the screen;
   - a screenshot path;
   - the `file:line` where identifiable;
   - a suggested fix.

   Do not edit code unless the user asked for fixes.

---
name: implement-feature
description: End-to-end workflow for implementing a MoMoney feature or screen change, from spec check through reuse search, layered implementation, tests, verification and progress update.
argument-hint: <feature description>
---

# Workflow: implement a feature

Feature: $ARGUMENTS

1. **Scope check**
   - Read `docs/agent/PROGRESS.md` (current phase gate) and the relevant section of `MoMoney_Project_Document.md`.
   - If the feature belongs to a phase not yet opened (e.g. real Binance or Room during the UI phase), stop and ask.
   - Note the acceptance criteria and the edge cases from spec §9.
2. **Reuse search**
   - Grep for existing models, use cases, components and formatters.
   - Load the area skills: `clean-architecture-mvvm`, plus `compose-ui`/`design-system`, `trading-correctness`, `kmp-shared-code`, `ktor-networking` or `room-persistence` as relevant.
3. **Plan the layers.** Work out what changes in each layer: domain (model, use case, interface), data (mock or real), DI (`AppContainer`), ViewModel (state, action), UI (screen or component) and navigation.
   - Prefer extending existing types.
   - For non-trivial plans, state the plan in two or three lines before coding.
4. **Implement bottom-up**
   - Order: domain → `commonTest` tests → data → wiring → ViewModel → UI.
   - Keep each change focused, and add no dependencies without an ADR.
5. **Verify**
   - Run `bash scripts/verify.sh`.
   - For UI changes, install on the emulator, walk the flow and take screenshots. Check:
     - light and dark themes;
     - the 360×640dp small screen;
     - loading, empty, error and stale states;
     - rotation, if the screen has input.
6. **Record**
   - Update `docs/agent/PROGRESS.md` (Completed, Outstanding, Known issues).
   - Add an ADR for any structural choice.
7. **Report**
   - What changed, listing files.
   - Verification actually performed, with results.
   - Anything left unverified or deferred.

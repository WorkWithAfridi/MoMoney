---
name: complete-milestone
description: Workflow for closing a MoMoney milestone or phase, covering scope audit against the spec, full verification, documentation and progress updates, and a stop at the phase gate.
argument-hint: <milestone or phase name>
---

# Workflow: complete a milestone

Milestone: $ARGUMENTS

1. **Audit scope.** List the milestone's deliverables from `MoMoney_Project_Document.md` (§2, §10, §11) and `docs/agent/PROGRESS.md`. Mark each one as done, partial or missing, with evidence (file or screen).
2. **Close the gaps,** or explicitly defer them with a reason. Missing P0 items block completion.
3. **Verify fully:**
   - run `/run-tests device`;
   - run `/review-architecture`;
   - run `/review-ui` on the screens that changed.
   - Fix important findings and list the rest.
4. **Update the docs:**
   - `docs/agent/PROGRESS.md`:
     - set the phase status and date;
     - move items to Completed;
     - refresh Outstanding and Known issues;
     - set the **next gate**.
   - `docs/agent/DECISIONS.md`: add ADRs for choices made during the milestone.
   - `README.md`: status, build steps and limitations, if they changed.
5. **Git:** only if the user asks.
   - Commit with a meaningful message.
   - Never push without approval.
   - Never commit `keystore.properties`, `*.jks` or `local.properties`.
6. **Report:**
   - deliverables vs. spec;
   - actual verification results;
   - limitations;
   - integration points for the next milestone.

   Then **stop** and wait for the user to open the next phase.

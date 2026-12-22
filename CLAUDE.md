@AGENTS.md
@docs/agent/PROGRESS.md

## Claude Code specifics

- **Project skills** live in `.claude/skills/` and load on demand. Use them when touching their area:
  - `kmp-shared-code`
  - `compose-ui`
  - `swiftui-demo`
  - `clean-architecture-mvvm`
  - `design-system`
  - `ktor-networking`
  - `room-persistence`
  - `trading-correctness`
  - `testing-debugging-review`
  - `build-release`
- **Workflows** are invoked as slash commands:
  - `/implement-feature`
  - `/fix-bug`
  - `/review-ui`
  - `/review-architecture`
  - `/run-tests`
  - `/complete-milestone`
- Architectural decisions are in `docs/agent/DECISIONS.md`. Read it before proposing structural or dependency changes.
- **Project memory belongs in `docs/agent/`**, so it is versioned and shared with other agents. Do not keep project facts only in personal memory.
- Scratch files such as screenshots and UI dumps go in the session scratchpad, never in the repo.

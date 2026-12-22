---
name: review-architecture
description: Workflow for auditing MoMoney's architectural boundaries, covering layering, commonMain purity, DI, single ownership, duplication, dependency hygiene and conformance to DECISIONS.md. Produces a findings list.
argument-hint: [path or area; default: whole repo]
---

# Workflow: architecture review

Scope: $ARGUMENTS (default: the whole repo).

1. **Load context.** Read `AGENTS.md`, `docs/agent/DECISIONS.md` and the `clean-architecture-mvvm` skill.
2. **Run the automated checks:**
   ```bash
   bash scripts/verify.sh --quick                                          # purity + tests
   grep -rn "import com.workwithafridi.momoney.data" androidApp/src/main/kotlin/com/workwithafridi/momoney/feature   # expect only DemoTools-related use
   grep -rnE "\b(Double|Float)\b" sharedLogic/src/commonMain/kotlin/com/workwithafridi/momoney/domain
   grep -rn "toPlainString()" sharedLogic androidApp
   grep -rn "GlobalScope\|runBlocking" sharedLogic/src/commonMain androidApp/src/main
   ```
3. **Check by hand:**
   - Dependency direction:
     - features depend on use cases and interfaces only;
     - data implements domain;
     - implementations are named only in `AppContainer`.
   - Single owners: one `MarketRepository` (one socket) and one `TradingRepository` (all wallet writes).
   - Financial logic exists only in `domain/trading`; there are no copies in ViewModels or Swift.
   - Duplication: components, formatters and mappers are reimplemented nowhere else (see the `design-system` catalog).
   - Dependencies:
     - all in `libs.versions.toml`;
     - no Compose Multiplatform;
     - no unused libraries;
     - commonMain dependencies are KMP-capable.
   - Conformance: the code matches every ADR, and any deviation is recorded.
   - Phase gate: no production integration code ahead of the phase in `PROGRESS.md`.
4. **Report** violations ordered by severity, each with `file:line`, the rule it breaks (AGENTS.md rule or ADR number) and a minimal fix. Propose ADR updates when a rule itself should change.

# AGENTS.md — How to work on this repo

Read this file first, every time, before writing any code.

## 1. Context files (always read)

1. `docs/scope.md` — requirements, domain model, package rules.
2. `docs/build-plan.md` — Phase 0 contract + Streams A/B/C/D task lists.
3. `README.md` — ID strategy, branch/style agreements.
4. This file (`AGENTS.md`) — workflow rules below.

Also inspect the code you will touch: `src/main/java/com/restaurant/...` and
`src/test/java/com/restaurant/...`. Do not assume an implementation exists — verify with
`read`/`grep` before claiming a task is done.

## 2. Progress check (mandatory before any work)

Before picking work:

1. Run `git status --short` and `git log --oneline -8` (or inspect the working tree if git is absent).
2. List what exists under `src/main/java/com/restaurant/` and `src/test/...`.
3. Map findings to `docs/build-plan.md`:
   - Phase 0 done = `pom.xml` compiles + model skeleton + service/repository interfaces exist.
   - Stream A done = `Order`/`OrderLine` logic + `billing/*` rules + `BillingService.generateBill` + tests.
   - Stream B done = `MenuCategory`/`MenuItem` linking + `MenuService` + in-memory + file repos + seed data + tests.
   - Stream C done = `Table`/`Reservation` + conflict detection + `TableService`/`ReservationService` + seating + tests.
   - Stream D done = CLI helpers + menus + `App.java` wiring + formatted output + integration test + README session.
4. State your assessment in one short paragraph (which phase/streams are done, what is missing).

## 3. One stream per session (hard rule)

- Pick **exactly ONE** stream: **A, B, C, or D** — the highest-priority incomplete one that is unblocked
  (priority: finish Phase 0 first, then B3 in-memory repos, then A/C, then D integration).
- Do **only** that stream's tasks from `docs/build-plan.md`. Do not touch other streams' packages:
  - A owns: `model/Order`, `model/OrderLine`, `model/Bill`, `billing/*`, `service/OrderService`, `service/BillingService`.
  - B owns: `model/MenuCategory`, `model/MenuItem`, `service/MenuService`, `repository/*` impls, seed data.
  - C owns: `model/Table`, `model/Reservation`, `service/TableService`, `service/ReservationService`, reservation exceptions.
  - D owns: `cli/*`, `App.java`, `ui/*`, README session, integration tests.
- Shared rules:
  - **Never change a service or repository interface** without explicit user approval.
  - CLI/UI must only call the service layer, never repositories, files, or model mutation internals.
  - No business logic in CLI/UI.
  - Add/extend unit tests for your stream. Run `mvn -q test` (or `javac` fallback) and report the result.
- **STOP** when your one stream's tasks are implemented + tested + verified compiling.
  Do not roll into the next stream. Summarise what you did, what remains, and which stream to do next.

## 4. Verification before finishing

- `mvn -q compile` (or `javac` if Maven is unavailable) must pass.
- `mvn -q test` must pass for your stream's tests; report pass/fail counts.
- No crashes on bad input for anything you touched; clear error messages via custom exceptions.
- Leave the tree in a compiling state. List files changed.

## 5. Scope guardrails (from scope.md)

Out of scope: real payments, accounts/login, networking, online booking, DB server.
CLI must be feature-complete before any UI work (Phase 2).

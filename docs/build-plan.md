# Build Plan: Restaurant Reservation & Ordering System

Four workstreams that run in parallel after a short shared setup. Each stream owns its own packages, so merge conflicts stay low. See `scope.md` for requirements.

## Phase 0: Shared Foundation (all 4, one session, do this first)

Nobody branches off until this is merged to `main`.

- [ ] Create the Maven project, `.gitignore`, README stub, JUnit 5 dependency
- [ ] Create the package structure from `scope.md`
- [ ] Commit the **model skeleton**: all model classes with fields, constructors, getters, and enums (`TableStatus`, `OrderStatus`). Logic can be empty.
- [ ] Commit the **service interfaces** (the contract between streams):

```java
MenuService:        addCategory, addItem, removeItem, getCategories, findItem(id)
TableService:       getAllTables, getAvailableTables(dateTime, partySize), seat(tableNo), release(tableNo), addTable, removeTable
ReservationService: reserve(...), cancel(id), listByDate(date)
OrderService:       openOrder(tableNo), addItem(orderId, itemId, qty, note), removeLine(orderId, lineId), getActiveOrder(tableNo), markPaid(orderId)
BillingService:     generateBill(orderId) -> Bill
```

- [ ] Commit the **repository interfaces** (`MenuRepository`, `TableRepository`, `ReservationRepository`, `OrderRepository`)
- [ ] Agree on branch naming (`feature/<stream>-<task>`), PR rules, and code style
- [ ] Agree on ID strategy (suggestion: `int` or `UUID` generated in the model)

**Output:** a compiling project where everything is stubbed. Streams can now work independently.

---

## Stream A: Orders & Billing (core of the OOP focus)

**Owns:** `model/Order`, `OrderLine`, `Bill`, `billing/*`, `service/OrderService`, `service/BillingService`

| # | Task | Depends on |
|---|---|---|
| A1 | Implement `Order` and `OrderLine`: add line, merge duplicate items, remove line, change quantity, status transitions | Phase 0 |
| A2 | Implement `Table <-> Order` association logic: one active order per table, order history per table | Phase 0 |
| A3 | Define `DiscountRule`, `TaxPolicy`, `ServiceChargePolicy` interfaces | Phase 0 |
| A4 | Implement rules: `PercentageTaxPolicy`, `FlatServiceCharge`, `CategoryDiscountRule` (for example, Drinks 20% off), optional time window | A3 |
| A5 | Implement `BillingService.generateBill`: walk Order -> Line -> Item -> Category, build per-category breakdown, apply discounts, tax, service charge | A1, A4 |
| A6 | Implement `OrderService` (open, add, remove, mark paid) using repository interfaces | A1, A2 |
| A7 | Unit tests: bill totals, rounding, discounts stacking, empty order, quantity changes | A5 |
| A8 | Stretch: split bill by N, daily sales summary | A5 |

**Can start immediately:** yes. Use hand-built `MenuItem` and `MenuCategory` objects in tests until Stream B lands.

---

## Stream B: Menu & Persistence

**Owns:** `model/MenuCategory`, `MenuItem`, `service/MenuService`, `repository/*` implementations, seed data

| # | Task | Depends on |
|---|---|---|
| B1 | Implement `MenuCategory` and `MenuItem` with the bidirectional link (adding an item to a category sets the item's category) | Phase 0 |
| B2 | Implement `MenuService` with validation (no duplicate names, no negative prices) | B1 |
| B3 | Implement in-memory versions of all four repositories (unblocks every other stream) | Phase 0 |
| B4 | Choose a format (JSON with Gson or Jackson, or CSV) and implement file-based repositories | B3 |
| B5 | Handle loading relationships correctly (items re-linked to categories, orders re-linked to tables) | B4 |
| B6 | Seed data loader: sample menu with 4 categories, 10 tables, a few reservations | B2, B3 |
| B7 | Unit tests: category/item linking, save and load round trip | B4, B5 |

**Priority:** finish B3 early (first few days), because every other stream wants working repositories for integration.

---

## Stream C: Tables & Reservations

**Owns:** `model/Table`, `Reservation`, `service/TableService`, `service/ReservationService`, reservation-related exceptions

| # | Task | Depends on |
|---|---|---|
| C1 | Implement `Table` behaviour: status transitions, capacity checks | Phase 0 |
| C2 | Implement `Reservation` model with validation (future date, party size > 0) | Phase 0 |
| C3 | Define reservation time slot rules (suggestion: fixed duration such as 90 minutes) and conflict detection | C2 |
| C4 | Implement `ReservationService`: reserve, cancel, list by date, throw `ReservationConflictException` | C3 |
| C5 | Implement `TableService`: list, add, remove, `getAvailableTables(dateTime, partySize)` with best fit suggestion | C1, C4 |
| C6 | Seating flow: seat a reservation or a walk-in, release a table after payment | C1, A6 (only for the release hook) |
| C7 | Unit tests: double booking, overlapping slots, capacity too small, cancelled reservation frees the slot | C4, C5 |

**Can start immediately:** yes. Use the in-memory repositories from B3 once available, or a local fake until then.

---

## Stream D: CLI, App Wiring & Integration (then UI lead)

**Owns:** `cli/*`, `App.java`, `ui/*`, README, integration tests

| # | Task | Depends on |
|---|---|---|
| D1 | Console input helpers: safe `readInt`, `readString`, `readMoney`, `readDate`, yes/no confirm, re-prompt on bad input | Phase 0 |
| D2 | Main menu and navigation skeleton (Menu, Tables, Reservations, Orders, Billing, Exit) | D1 |
| D3 | CLI screens written against the service **interfaces** using temporary stubs or mocks | D2 |
| D4 | `App.java`: manual dependency injection, wire repositories to services to CLI | B3 and service stubs |
| D5 | Formatted output: table list, menu grouped by category, bill printout with aligned columns | D3 |
| D6 | Replace stubs with real services as other streams merge; run end to end | A, B, C progress |
| D7 | Integration tests for the full flow: reserve, seat, order, bill, pay, release | D6 |
| D8 | README: setup, run, sample session | D6 |

**Can start immediately:** yes. This stream is the integration point, so D owns the weekly "does it all run together" check.

---

## Phase 1 Milestone: CLI Complete

Target: all "Must have" items in `scope.md` working from a clean clone.

- [ ] Merge all streams, resolve conflicts
- [ ] Run the full demo script: reserve a table, seat the party, order across 3 categories, generate a bill with a discount, pay, confirm the table is free
- [ ] Fix bugs, check test coverage on billing and reservations
- [ ] Rebalance work if one stream is far ahead

## Phase 2: UI (stretch, only after Phase 1 milestone)

Everyone builds one screen against the **existing service layer**. No service changes unless a bug is found.

| Member | UI piece |
|---|---|
| A | Order screen (pick table, add items by category tabs, live running bill panel) and Bill view |
| B | Menu editor screen and shared styling/theme |
| C | Table floor view (colour coded by status) and reservation form/calendar list |
| D | Main window, navigation, app launcher, wiring, final integration and packaging |

Framework: Swing by default (no extra dependencies). Switch to JavaFX only if the team already has experience with it.

## Working Agreements

- Small PRs, reviewed by at least one other member within 24 hours
- No direct pushes to `main`
- Service interfaces change only by team agreement, since three other streams depend on them
- 15-minute sync twice a week: what is done, what is blocked, what interface change is needed
- Each member writes tests for their own stream

## Dependency Overview

```
Phase 0 (all)
   |
   +-- A: Orders & Billing -----+
   +-- B: Menu & Persistence ---+--> Phase 1 integration (D leads) --> Phase 2 UI
   +-- C: Tables & Reservations-+
   +-- D: CLI & Wiring ---------+
```

Cross-stream touchpoints to watch: B3 (in-memory repos) unblocks everyone, A needs menu objects from B for realistic tests, C6 needs the order release hook from A6, and D needs all service implementations to finish integration.

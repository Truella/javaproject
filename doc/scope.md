# Restaurant Table Reservation & Ordering System

**Language:** Java 25 (latest LTS) | **Build:** Maven | **Tests:** JUnit 5
**Team size:** 4 | **Priority:** CLI first, then a desktop UI (stretch)

## 1. Goal

Build a system that lets restaurant staff reserve tables, seat guests, take orders against a table, and generate a bill dynamically from whatever the table has ordered.

**OOP focus:** the association between `Table`, `Order`, and `MenuCategory` objects, and how a bill is computed live from those associations instead of being stored as a fixed number.

## 2. Core Domain Model

| Class | Responsibility |
|---|---|
| `MenuCategory` | Groups menu items (Starters, Mains, Drinks, Desserts). Holds a list of `MenuItem`. Can carry a category-level discount rule. |
| `MenuItem` | Name, base price, belongs to exactly one `MenuCategory`. |
| `Table` | Table number, capacity, status (`AVAILABLE`, `RESERVED`, `OCCUPIED`). Holds at most one active `Order`. |
| `Reservation` | Guest name, phone, party size, date and time, assigned `Table`. |
| `Order` | Belongs to one `Table`. Holds a list of `OrderLine`. Has a status (`OPEN`, `SERVED`, `PAID`). |
| `OrderLine` | A `MenuItem`, quantity, optional note. |
| `Bill` | Generated from an `Order`. Contains subtotal, per-category breakdown, discounts, tax, service charge, grand total. |

### Key associations

- `Table` 1 ---- 0..1 `Order` (active order), and 1 ---- * `Order` (history)
- `Order` 1 ---- * `OrderLine` ---- 1 `MenuItem`
- `MenuItem` * ---- 1 `MenuCategory` (bidirectional: category knows its items, item knows its category)
- `Reservation` * ---- 1 `Table`
- `Bill` is derived from `Order`; it is never edited directly

### Dynamic bill generation

The bill is recalculated every time it is requested by walking `Table -> Order -> OrderLine -> MenuItem -> MenuCategory`. This means:

- Adding or removing a line changes the bill immediately.
- Category-level rules apply automatically (for example, "Drinks 20% off during happy hour").
- Totals per category appear on the bill because each line knows its category.
- Tax, service charge, and discounts are pluggable (Strategy pattern), not hardcoded.

## 3. Functional Requirements

### Must have (CLI, version 1)

1. **Menu management:** add, edit, remove categories and items; list the menu grouped by category.
2. **Table management:** list tables and their status; add or remove tables.
3. **Reservations:** create, cancel, and list reservations by date; prevent double booking of the same table and time slot; suggest tables that fit the party size.
4. **Seating:** seat a reserved or walk-in party at a table (status becomes `OCCUPIED`).
5. **Ordering:** open an order for a table, add or remove items, change quantities, add notes.
6. **Billing:** generate an itemised bill with category breakdown, discount, tax, service charge, and total.
7. **Payment and release:** mark the order `PAID`, free the table.
8. **Persistence:** save and load menu, tables, reservations, and order history between runs (JSON or CSV files).
9. **Input validation:** no crashes on bad input; clear error messages.

### Should have

- Split bill (equal split by N people).
- Daily sales summary (total revenue, revenue per category, top items).
- Seed data so the app is demoable on first run.

### Stretch (UI, version 2)

Desktop UI built on the same service layer (Swing is the default since it ships with the JDK; JavaFX is fine if the team prefers it). Screens: table floor view, reservation form, order screen, bill view, menu editor.

## 4. Non-Functional Requirements

- Clean layering: `model`, `service`, `repository`, `cli`, `ui`. **CLI and UI must only talk to the service layer**, never to models directly or to files.
- No business logic inside CLI or UI code.
- Use interfaces for services and repositories so work can be done in parallel against stubs.
- Unit tests for billing, reservation conflict detection, and order operations.
- Code style: Google Java Style or a style the team agrees on, enforced by review.
- Git workflow: feature branches, pull requests, at least one reviewer per PR.

## 5. OOP Concepts to Demonstrate

- **Encapsulation:** private fields, controlled mutation (for example, only `Order` can add `OrderLine`s).
- **Association and composition:** `Order` composes `OrderLine`; `Table` associates with `Order`; `MenuCategory` aggregates `MenuItem`.
- **Abstraction and polymorphism:** `DiscountRule` and `TaxPolicy` interfaces with multiple implementations.
- **Interfaces and dependency injection:** services depend on repository interfaces.
- **Enums:** `TableStatus`, `OrderStatus`.
- **Exceptions:** custom exceptions such as `TableUnavailableException`, `ReservationConflictException`, `ItemNotFoundException`.

## 6. Suggested Package Structure

```
src/main/java/com/restaurant/
  model/        Table, Order, OrderLine, MenuCategory, MenuItem, Reservation, Bill, enums
  service/      MenuService, TableService, ReservationService, OrderService, BillingService
  billing/      DiscountRule, TaxPolicy, ServiceChargePolicy and implementations
  repository/   interfaces + in-memory and file-based implementations
  exception/    custom exceptions
  cli/          console menus and input helpers
  ui/           (stretch) Swing or JavaFX views
  App.java      wiring and entry point
src/test/java/com/restaurant/   mirrors main
```

## 7. Out of Scope

- Real payment processing
- User accounts, roles, and login
- Networked or multi-device access
- Online customer-facing booking
- Database server (file persistence is enough)

## 8. Definition of Done

- All "Must have" CLI features work end to end from a fresh clone with seed data.
- Billing, reservation, and order logic covered by unit tests.
- README with setup and run instructions.
- Every member can explain the association between `Table`, `Order`, and `MenuCategory` and walk through one bill calculation.
- (Stretch) UI covers reservation, ordering, and billing flows.

## 9. Risks

| Risk | Mitigation |
|---|---|
| Merge conflicts from shared model classes | Phase 0: agree on and commit the model skeleton before anyone branches |
| Integration surprises | Agree on service interfaces in Phase 0; integrate weekly, not at the end |
| Scope creep into UI too early | CLI must be feature complete before any UI work starts |
| Uneven workload | Review the plan after Phase 1 and rebalance |

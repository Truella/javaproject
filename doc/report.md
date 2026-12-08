# Restaurant Table Reservation & Ordering System — Project Report

> Course / team / date: _fill in_. Companion files: `docs/scope.md` (requirements),
> `docs/build-plan.md` (work plan), `README.md` (setup + sample session).

## 1. Introduction and objectives

The project is a management system for restaurant staff (not customers) that covers the
full dine-in workflow: maintain the menu, manage tables, take reservations, seat guests,
take orders against a table, generate an itemised bill, take payment, and free the table.
It ships with two front ends over one shared service layer: a console interface (CLI,
version 1) and a desktop GUI (Swing, version 2 stretch goal). Data persists between runs
as JSON files, so no database server is needed.

## 2. Object-oriented concepts applied

- **Encapsulation.** Model fields are private with controlled mutation. Example:
  `model/Order.java` exposes lines only as an unmodifiable view; lines change only via
  `addLine`, `removeLine`, `changeQuantity`, and status moves only through
  `markServed`/`markPaid`.
- **Association and composition.** The core of the project is the chain
  `Table → Order → OrderLine → MenuItem → MenuCategory`
  (`model/Table.java`, `Order.java`, `OrderLine.java`, `MenuItem.java`,
  `MenuCategory.java`). `Order` *composes* its lines; a `MenuItem` belongs to exactly
  one `MenuCategory` while the category aggregates its items (bidirectional link kept
  consistent by `MenuCategory.addItem`).
- **Abstraction and polymorphism (Strategy pattern).** Billing rules are pluggable
  interfaces in `billing/`: `DiscountRule`, `TaxPolicy`, `ServiceChargePolicy`, with
  implementations such as `CategoryDiscountRule`, `PercentageTaxPolicy`,
  `FlatServiceCharge`. `BillingService.generateBill` applies whatever rules are wired
  in `App.java` — no code change needed to change the offer.
- **Interfaces and dependency injection.** Every service (`service/MenuService`,
  `TableService`, `ReservationService`, `OrderService`, `BillingService`) and repository
  is an interface. `App.java` wires file-backed repositories into the default service
  implementations manually, and both the CLI and the UI depend only on the interfaces.
  This is what let four workstreams build in parallel and what lets two front ends
  share one backend.
- **Enums.** `TableStatus` (`AVAILABLE`, `RESERVED`, `OCCUPIED`) and `OrderStatus`
  (`OPEN`, `SERVED`, `PAID`) model lifecycles; illegal transitions throw
  `IllegalStateException` (e.g. seating an `OCCUPIED` table).
- **Custom exceptions.** `TableUnavailableException`, `ReservationConflictException`,
  `ItemNotFoundException`, `OrderNotFoundException` (`exception/`) give clear,
  domain-meaningful errors instead of crashes or nulls.

## 3. Domain model and key associations

| Class | Role |
|---|---|
| `MenuCategory` | Group (Starters, Mains, Drinks, Desserts); holds its items; can carry a discount rule |
| `MenuItem` | Name + base price; belongs to one category |
| `Table` | Number (identity), capacity, status; at most one active order |
| `Reservation` | Guest, phone, party size, date/time, assigned table |
| `Order` | Belongs to one table; holds lines; status `OPEN → SERVED → PAID` |
| `OrderLine` | One item × quantity + optional note; quantities always > 0 |
| `Bill` | Derived snapshot: per-category subtotals, subtotal, discount, tax, service charge, total |

Identity strategy: tables use their human-visible number; everything else uses a UUID
string generated in the model constructor. References are stored as plain ids/numbers,
so file persistence stays simple and the service layer re-links objects on load.

## 4. Dynamic bill generation (the central idea)

A `Bill` is never stored or edited — it is recomputed on every request by walking
`Order → lines → item → category`. Adding/removing a line therefore changes the next
bill automatically; category rules apply because each line knows its category; totals
per category fall out of the same walk. Worked example from the default wiring in
`App.java` (20% off Drinks, 10% tax, 2.00 flat service charge), for 2 × Cola at 2.50:

subtotal 5.00 − discount 1.00 = taxable 4.00; tax 0.40 + service 2.00 → **total 6.40**.
Bill splitting (`billing/BillSplitter.java`) divides the grand total across N people to
the penny, with remainder pennies going to the earliest shares.

## 5. Architecture and layering

```
src/main/java/com/restaurant/
  model/       Table, Order, OrderLine, MenuCategory, MenuItem, Reservation, Bill, enums
  service/     interfaces + Default* implementations
  billing/     DiscountRule, TaxPolicy, ServiceChargePolicy + implementations, BillSplitter, Money
  repository/  interfaces + InMemory* + File* (JSON via Gson) + SeedDataLoader
  exception/   domain exceptions
  cli/         console screens + InputHelper + BillPrinter + MainMenu
  ui/          Swing panels + MainWindow + UiLauncher + UiTheme + DateTimePicker
  App.java     manual DI wiring + entry point (CLI by default, `--ui` for the GUI)
```

Rules enforced throughout: CLI and UI call **only** the service layer (never
repositories, files, or model internals), and contain **no business logic** — they
format, prompt, and display. Reservations use fixed 90-minute slots; double booking the
same table in overlapping slots throws `ReservationConflictException`, and
`getAvailableTables` suggests best-fit tables (smallest capacity that fits the party).

## 6. The CLI: how it works

Run: `mvn -q compile exec:java -Dexec.mainClass=com.restaurant.App` (or
`java -jar target/…jar`). Menus are numbered; `0` always goes back; every prompt
reprompts on bad input with an example (`yyyy-MM-dd HH:mm`), and errors name the valid
range. The main menu lists five sections:

1. **Menu** — show the menu grouped by category; add categories/items; remove items
   (validates unique names, non-negative prices).
2. **Tables** — list status; add/remove tables; seat a party; release a table.
3. **Reservations** — list by date; book (guest → party size → date/time → suggested
   tables → pick); cancel by selecting from the day's list.
4. **Orders** — open an order for a seated table; show the active order; add items by
   category; remove lines; change quantities (remove + re-add, since the service has no
   update operation).
5. **Billing** — show the itemised bill (`cli/BillPrinter.java`: lines grouped by
   category, then subtotals, discount, tax, service, total); split preview; pay (marks
   `PAID`) and release the table.

End-to-end flow: reserve → seat (`OCCUPIED`) → open order → add items across
categories → bill (discount applies) → pay → table `AVAILABLE`.

## 7. The desktop UI: how it works

Run: same command with `-Dexec.args="--ui"`, i.e.
`com.restaurant.App --ui` (also accepts `ui`, `--gui`). The same wired services are
passed to `ui/UiLauncher`, which applies the Nimbus look-and-feel and shows
`ui/MainWindow`: a header, a sidebar navigator (Tables, Reservations, Orders, Billing,
Menu), and a status bar. Panels refresh each other when you switch tabs.

- **Tables** — floor view: one tappable tile per table, tinted/bordered by status
  (green/orange/red), with a legend; tap a tile to select it, then add/seat/release.
- **Reservations** — list-by-date plus a booking form with a calendar date picker
  (`ui/DateTimePicker.java`: spinner + month-grid popup + hour/minute spinners, pure
  Swing), availability check filling the table dropdown, reserve, and cancel-selected.
- **Orders** — pick a table, open/load its order, add items by category with quantity
  and note, remove lines, set quantities, with a **live bill panel** recomputed after
  every change.
- **Billing** — itemised bill for a table, split preview, pay-and-release with
  confirmation dialog.
- **Menu** — add categories/items, remove the selected item, grouped read-only view.

## 8. Persistence and seed data

Repositories persist as JSON under `data/` (`menu.json`, `tables.json`,
`reservations.json`, order history likewise) using Gson; in-memory implementations
exist for tests and parallel development. On first run, `SeedDataLoader` seeds
4 categories with 10 items (Starters, Mains, Drinks, Desserts), 10 tables
(1–4 seat 2; 5–8 seat 4; 9–10 seat 6), and 3 reservations — so the app is demoable
immediately. Relationships are re-linked on load (lines → items → categories).

## 9. Testing

JUnit 5, 56 tests, all passing (`mvn test`). Coverage: bill totals, rounding, discount
stacking, empty orders and quantity changes; bill splitting; category/item linking;
table status transitions; reservation validation, overlapping-slot conflicts, capacity
checks, cancellation freeing the slot; menu save/load round trip; and `EndToEndFlowTest`
(reserve → seat → order across 3 categories → bill with discount → pay → release)
against the real services with in-memory repositories.

## 10. Limitations and future work

Out of scope by design: real payments, logins/roles, networking, customer-facing
online booking, and a database server. The one planned item not yet built is the daily
sales summary (Stream A, task A8: total revenue, revenue per category, top items).
Natural next steps: that summary with a UI/CLI report screen, and optionally a JavaFX
frontend — the service layer already supports it unchanged.

# Restaurant Table Reservation & Ordering System

Java 17+ / Maven / JUnit 5. CLI first, desktop UI stretch. See `doc/scope.md` and `doc/build-plan.md`.

## ID strategy (Phase 0 agreement)

- `Table` is identified by `int tableNumber` (human-visible number).
- Everything else uses `String id` generated as `UUID.randomUUID().toString()` inside the model constructor:
  `MenuCategory`, `MenuItem`, `Reservation`, `Order`, `OrderLine`.
- Foreign keys are plain ids / table numbers, not object graphs, so file persistence stays simple.
  Service layer re-links objects (e.g. `OrderLine` -> `MenuItem` -> `MenuCategory`) when loading.

## Branch naming / PR rules / style (Phase 0 agreement)

- Branches: `feature/<stream>-<task>`, e.g. `feature/a-billing-service`, `feature/b-file-repos`.
- No direct pushes to `main`. Small PRs, one reviewer, review within 24h.
- Service interfaces change only by team agreement (see `doc/build-plan.md` Phase 0 contract).
- Style: Google Java Style (or team-agreed equivalent). 2-space? No — Google default: 2-space indent, 100-col limit.

## Setup

Requires Java 17+ and Maven 3.8+.

```bash
mvn compile
mvn test
mvn package
java -jar target/restaurant-reservation-ordering-1.0.0-SNAPSHOT.jar
```

If `mvn` is missing: `brew install maven` (macOS) or download from https://maven.apache.org/download.cgi

## Run

```bash
mvn -q compile exec:java -Dexec.mainClass=com.restaurant.App
# or after package:
java -jar target/restaurant-reservation-ordering-1.0.0-SNAPSHOT.jar
```

Current state: CLI complete (Phase 1). All streams merged: menu/persistence (B),
orders/billing (A), tables/reservations (C), CLI + wiring (D).
Data persists as JSON under `data/` (gitignored); seed data loads on first run.

## Layout

```
src/main/java/com/restaurant/
  model/       Table, Order, OrderLine, MenuCategory, MenuItem, Reservation, Bill, enums
  service/     interfaces only in Phase 0
  billing/     DiscountRule, TaxPolicy, ServiceChargePolicy interfaces
  repository/  interfaces only in Phase 0
  exception/   custom exceptions
  cli/         console menus (Stream D)
  ui/          stretch Swing/JavaFX (Phase 2)
  App.java     manual DI wiring + entry point
```

## Sample session (D8)

First run seeds 4 categories, 10 tables, and 3 reservations into `data/*.json`.

```
=== Main menu ===
1. Menu — browse and edit categories and items
2. Tables — list status, seat and release guests
3. Reservations — list by date, book, and cancel
4. Orders — open an order, add/remove items
5. Billing — show the bill, split, take payment
0. Exit
Choice: 1
--- Menu: categories and items ---
1. Show the full menu
...
[Drinks]
  <id>  Cola  2.50
...

=== Main menu ===
Choice: 3 → 2. Make a reservation
Guest name: Dana / Phone: 555-0104 / Party size: 2
Date and time [yyyy-MM-dd HH:mm]: 2026-12-25 19:00
Suggested tables (best fit first):
  1. Table 2 (seats 2, AVAILABLE)
Pick table number from the list above (0 to cancel): 1
Reserved table 2 for Dana (id 3f9a1c2e).

=== Main menu ===
Choice: 2 → 4. Seat a party → Table number: 2   (OCCUPIED)
Choice: 4 → 1. Open an order for a table → 2
       → 3. Add an item to the order → Drinks → Cola → Quantity: 2
Choice: 5 → 1. Show the bill for a table → 2

Bill for table 2  (order 9b2de4f1)
------------------------------------------------
[Drinks]
  Cola                      2 x   2.50 =    5.00
------------------------------------------------
  Subtotal (Drinks)                 5.00
  Subtotal                          5.00
  Discount                         -1.00
  Tax                               0.40
  Service charge                    2.00
  TOTAL                             6.40
Choice: 5 → 3. Take payment and free the table → confirm y
Paid. Table 2 is free.
```

Billing rules wired in `App.java`: 20% off Drinks, 10% tax, 2.00 flat
service charge. Math: subtotal 5.00 − discount 1.00 = taxable 4.00;
tax 0.40 + service 2.00 = total 6.40.

## Desktop UI (Phase 2, Stream D)

Same service layer as the CLI — no business logic in the UI, service calls only.

```bash
mvn -q compile exec:java -Dexec.mainClass=com.restaurant.App -Dexec.args="--ui"
# or without Maven (uses lib/*.jar):
javac -cp "lib/gson-2.11.0.jar" -d out $(find src/main/java -name "*.java")
java -cp "out:lib/gson-2.11.0.jar" com.restaurant.App --ui
```

Tabs: **Tables** (colour-coded floor view: green AVAILABLE, orange RESERVED,
red OCCUPIED; add/remove/seat/release), **Reservations** (list by date,
check availability, reserve, cancel), **Orders** (open/load order, add items
by category with live bill panel, remove/change quantity), **Billing** (itemised
bill, split preview, pay and release), **Menu** (add categories/items, remove
items, grouped view).

## Web UI — static (host on GH Pages / Vercel)

Zero-build static port in `docs/` (`index.html` + `styles.css` + `app.js`),
served by GitHub Pages branch mode (`main` + `/docs`).
Same rules as the Java services (20% off Drinks, 10% tax, $2.00 service,
90-minute reservation slots); persistence via `localStorage` instead of
`data/*.json`. Opens on a customer self-service booking view (book by
party/time, manage bookings by phone) with a Staff dropdown for the full
desk (tables, reservations, orders, billing, menu). Customer bookings enter
pending for staff confirm/decline; statuses (pending → seated → completed)
are separate from table statuses. See `docs/README.md`
for preview + deploy steps.

## Live API + UI (local presenting, Stream D)

The static demo above duplicates the Java rules in JavaScript. `live/` +
`src/main/java/com/restaurant/api/` is the real thing: an embedded HTTP
server over the unchanged service layer, with a thin fetch client.

```bash
javac -cp "lib/gson-2.11.0.jar" -d out $(find src/main/java -name "*.java")
java -cp "out:lib/gson-2.11.0.jar" com.restaurant.App --serve 8080
# open http://localhost:8080  (add --fresh for clean seed data)
```

Bookings enter pending for staff confirm/decline; statuses are kept by the
API layer (`data/booking-status.json`) so no service or model changes were
needed. See `live/README.md` for the endpoint list.

# Presentation slides — Restaurant Reservation & Ordering System

> ~10 minutes, ~11 slides. DEMO marks a live demo; NOTE marks a speaker note.
> Convert to slides by splitting on `---` (each H2 is one slide).

## 1. Title

- Restaurant Table Reservation & Ordering System
- Reserve · Seat · Order · Bill · Pay — CLI + desktop UI on one service layer
- NOTE: introduce the team, then the one-sentence pitch: staff software covering the
  whole dine-in workflow, demoable from a fresh clone.

---

## 2. The problem and the goal

- Staff juggle reservations, seating, orders, and bills — on paper they drift apart
- Goal: one system where the bill is *derived* from what the table ordered, always live
- CLI first (must-have), desktop UI as the stretch — both on the same backend
- NOTE: frame everything after this as serving that one goal.

---

## 3. Domain model: the chain that matters

- `Table → Order → OrderLine → MenuItem → MenuCategory`
- Table: at most one active order · Order composes its lines · Item knows its category
- Statuses: table `AVAILABLE → RESERVED → OCCUPIED`; order `OPEN → SERVED → PAID`
- DEMO (UI, Tables tab): point at the colour-coded floor tiles.
- NOTE: if the audience remembers one diagram, it is this chain.

---

## 4. OOP concepts we actually used

- Encapsulation: `Order` mutates lines only via `addLine`/`removeLine`/`changeQuantity`
- Strategy pattern: `DiscountRule` / `TaxPolicy` / `ServiceChargePolicy` are pluggable
- Interfaces + DI: services and repositories are interfaces; `App.java` wires them
- Enums + custom exceptions: lifecycle states, `ReservationConflictException`, …
- NOTE: each concept maps to a file — name them if asked.

---

## 5. Architecture: two front ends, one backend

- `model` → `service` → `repository` (+ `billing` strategies); `cli` + `ui` on top
- Golden rule: UI/CLI call **services only**, contain **zero business logic**
- Persistence: JSON files via Gson; in-memory repos for tests; seed data on first run
- NOTE: this layering is what let 4 workstreams build in parallel.

---

## 6. Dynamic billing (the centrepiece)

- A bill is recomputed on every request — never stored, never edited
- Walk: order → lines → item → category → per-category subtotals → discounts → tax
- Worked example (2 × Cola @ 2.50; 20% Drinks off, 10% tax, 2.00 service):
  5.00 − 1.00 = 4.00 → +0.40 +2.00 = **6.40**
- DEMO (UI, Orders tab): add a drink, watch the live bill panel change.
- NOTE: this is the OOP-focus payoff — pause here for questions.

---

## 7. CLI tour

- One numbered menu, five sections: Menu · Tables · Reservations · Orders · Billing
- Guided flows: booking suggests best-fit tables; prompts show formats; `0` goes back
- DEMO (terminal): reserve → seat → open order → add items → bill → pay → table free.
- NOTE: keep the demo to the script in `README.md` — it takes ~2 minutes.

---

## 8. Desktop UI tour

- Launch: `App --ui` — same services, new skin (sidebar, header, status bar)
- Tables: tappable floor tiles · Reservations: calendar date picker
- Orders: add-by-category + live bill · Billing: split preview + pay-and-release
- DEMO (app): book with the calendar picker, tile-seat the table, order, pay.
- NOTE: stress that no service code changed to gain the UI.

---

## 9. Reservations done right

- 90-minute slots; overlapping bookings on one table are rejected with a clear error
- `getAvailableTables` suggests the smallest table that fits the party
- Cancelling frees the slot; seating and release move the table lifecycle
- NOTE: mention the conflict-detection tests if asked about correctness.

---

## 10. Testing and quality

- JUnit 5, 56 tests green: billing math/rounding, discounts, splitting, order ops,
  table transitions, reservation conflicts, persistence round trip
- `EndToEndFlowTest`: reserve → seat → order → bill → pay → release on real services
- Input layer never crashes: every prompt reprompts; services validate everything
- NOTE: run `mvn test` live only if time allows — it takes seconds.

---

## 11. Limits, next steps, Q&A

- Done: full CLI + UI, persistence, seed data, tests
- Not built: daily sales summary (planned); out of scope: payments, logins, networking
- Next: sales-summary report screen; JavaFX frontend possible with zero service changes
- Q&A.
- NOTE: anticipated questions — "why not a database?" (file JSON is enough, zero ops);
  "why Swing?" (ships with the JDK); "where is the bill stored?" (nowhere — derived).

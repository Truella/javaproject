# Static Web UI — host on GH Pages or Vercel

Pure static site (no build step, no server). It ports the Java service rules to
JavaScript so it can run anywhere static files are served.

Two views, switched with the dropdown in the header:

- **Book a table (default):** customer self-service. Pick date/time, party
  size, name and phone; check availability and submit (best-fit table assigned
  automatically, table numbers never shown). The booking enters pending with a
  reference code — quote it on arrival. Look up and cancel your bookings by
  phone, browse the menu by category. Note: customer-facing booking is out of
  scope for the Java app (`doc/scope.md` §7); it exists here only because
  static hosting makes the real-life flow easy to demo.
- **Staff:** tables (pick a table from the dropdown, seat/release/remove, plain
  status list), reservations (pending bookings to confirm or decline, mark
  arrived, seat linked to the booking, no-show, cancel, search by name/ref/
  phone, new booking with optional table override, filter by date), orders,
  billing with split, daily sales, menu editor with category filter. Staff
  validation and the 90-minute overlap rule match the Java services exactly.

Billing: subtotal → 20% off Drinks → 10% tax + $2.00 flat service
(mirrors `DefaultBillingService` + `App.java` wiring). Empty bills carry no
tax/service; discounts never exceed the subtotal.

- Reservation statuses are separate from table statuses: pending →
  confirmed → arrived → seated → completed, plus cancelled / no-show
  (mirrors the agreed two-sided flow; the Java model has no status field).
- Reservations hold a table for 90 minutes; overlapping bookings on the same
  table are rejected (mirrors `DefaultReservationService`). Pending bookings
  hold their slot too. Closed bookings (cancelled, no-show, completed) never
  block tables.
- Tables use `AVAILABLE / RESERVED / OCCUPIED` with the same transitions as
  `DefaultTableService`. Paying an order completes that table's seated visit.
- Persistence is browser `localStorage` (key `restaurant-web-v1`) instead of
  `data/*.json`. Seed menu (4 categories, 10 items) and 10 tables match
  `SeedDataLoader`.

- Billing: subtotal → 20% off Drinks → 10% tax + $2.00 flat service
  (mirrors `DefaultBillingService` + `App.java` wiring). Empty bills carry no
  tax/service; discounts never exceed the subtotal.
- Reservations: 90-minute slots, overlap rejection, best-fit-first suggestions
  (mirrors `DefaultReservationService` + `DefaultTableService`).
- Tables: `AVAILABLE / RESERVED / OCCUPIED` with the same transition rules.
- Persistence: browser `localStorage` (key `restaurant-web-v1`) instead of
  `data/*.json`. Seed menu (4 categories, 10 items) and 10 tables match
  `SeedDataLoader`.

## Preview locally

```bash
cd docs
python3 -m http.server 8080
# open http://localhost:8080
```

## Deploy to GitHub Pages

Branch mode (`Deploy from a branch`) only offers `/ (root)` or `/docs` in the
folder dropdown — that is why the site lives in `docs/`. To publish:

1. Push this repo to GitHub.
2. Settings → Pages → Build and deployment → Source: **Deploy from a branch**,
   branch `main`, folder `/docs`.
3. Open the published URL (e.g. `https://<user>.github.io/<repo>/`).

## Deploy to Vercel

1. `vercel` dashboard → Add New Project → import this repo.
2. Set **Root Directory** to `docs`, framework preset “Other”, no build command, output `.`.
   Or via CLI: `cd docs && npx vercel --prod`.
3. Done — the app is static, so no env vars or server config needed.

## Files

- `index.html` — tabs: Tables, Reservations, Orders, Billing, Menu.
- `styles.css` — styling only.
- `app.js` — service layer port + rendering. DOM code only calls services.
- `.nojekyll` — lets GH Pages serve files as-is.

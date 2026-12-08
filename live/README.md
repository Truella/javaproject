# Live UI — frontend talking to the real Java backend

Same screens and flows as the static demo in `docs/`, but every action is an
HTTP call to `com.restaurant.api.ApiServer` — the Java service layer
(`Default*Service` over the file repositories) is the single source of truth.
No logic is duplicated in JavaScript.

## Present locally

```bash
# from the repo root (uses lib/*.jar, no Maven needed)
javac -cp "lib/gson-2.11.0.jar" -d out $(find src/main/java -name "*.java")
java -cp "out:lib/gson-2.11.0.jar" com.restaurant.App --serve 8080
# open http://localhost:8080
```

- `--fresh` wipes `data/*.json` first for clean seed data:
  `... com.restaurant.App --fresh --serve 8080`
- `--serve [port]` (default 8080). The server also serves this folder, so the
  UI and API are same-origin — no CORS setup needed.
- Booking statuses (`PENDING` → … → `COMPLETED`) live in
  `data/booking-status.json`, kept by the API layer; the Java domain model is
  unchanged. Customer bookings enter pending; desk bookings are confirmed
  immediately by staff.

## API sketch

- `GET /api/menu`, `POST /api/menu/categories`, `POST /api/menu/items`, `DELETE /api/menu/items?id=`
- `GET /api/tables`, `POST /api/tables`, `DELETE /api/tables?number=`, `POST /api/tables/seat|release`
- `GET /api/availability?dateTime=&partySize=`, `GET /api/reservations?date=[&phone=]`
- `POST /api/reservations` (→ pending), `.../confirm|decline|cancel|arrive|seat|noshow`
- `GET /api/orders/active?table=`, `POST /api/orders/open|lines|lines/qty`, `DELETE /api/orders/lines`
- `GET /api/bill?table=|orderId=`, `POST /api/bill/split|pay`, `GET /api/sales?date=`

Errors are JSON `{error: message}` with 400 (bad input), 404 (unknown
id/table/order), 409 (double booking, occupied table, illegal transition).

## Files

- `index.html`, `styles.css` — same layout as the static demo (plus a Java API badge).
- `app.js` — thin fetch client; rendering mirrors the static UI.

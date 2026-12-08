# Static Web UI — host on GH Pages or Vercel

Pure static site (no build step, no server). It ports the Java service rules to
JavaScript so it can run anywhere static files are served:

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
cd web
python3 -m http.server 8080
# open http://localhost:8080
```

## Deploy to GitHub Pages

Option A — serve `web/` from `main`:

1. Push this repo to GitHub.
2. Settings → Pages → Build and deployment → Deploy from branch → `main` → folder `/web`.
3. Open the published URL (e.g. `https://<user>.github.io/<repo>/`).

Option B — project site from `gh-pages` branch:

```bash
git subtree push --prefix web origin gh-pages
# then set Pages source to branch gh-pages, folder /
```

## Deploy to Vercel

1. `vercel` dashboard → Add New Project → import this repo.
2. Set **Root Directory** to `web`, framework preset “Other”, no build command, output `.`.
   Or via CLI: `cd web && npx vercel --prod`.
3. Done — the app is static, so no env vars or server config needed.

## Files

- `index.html` — tabs: Tables, Reservations, Orders, Billing, Menu.
- `styles.css` — styling only.
- `app.js` — service layer port + rendering. DOM code only calls services.
- `.nojekyll` — lets GH Pages serve files as-is.

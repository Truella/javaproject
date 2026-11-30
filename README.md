# Restaurant Table Reservation & Ordering System

Java 17+ / Maven / JUnit 5. CLI first, desktop UI stretch. See `docs/scope.md` and `docs/build-plan.md`.

## ID strategy (Phase 0 agreement)

- `Table` is identified by `int tableNumber` (human-visible number).
- Everything else uses `String id` generated as `UUID.randomUUID().toString()` inside the model constructor:
  `MenuCategory`, `MenuItem`, `Reservation`, `Order`, `OrderLine`.
- Foreign keys are plain ids / table numbers, not object graphs, so file persistence stays simple.
  Service layer re-links objects (e.g. `OrderLine` -> `MenuItem` -> `MenuCategory`) when loading.

## Branch naming / PR rules / style (Phase 0 agreement)

- Branches: `feature/<stream>-<task>`, e.g. `feature/a-billing-service`, `feature/b-file-repos`.
- No direct pushes to `main`. Small PRs, one reviewer, review within 24h.
- Service interfaces change only by team agreement (see `docs/build-plan.md` Phase 0 contract).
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

Current state: Phase 0 skeleton only — models, service/repository interfaces, CLI stub.
Streams A/B/C/D build on top of these interfaces without changing them unless the team agrees.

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

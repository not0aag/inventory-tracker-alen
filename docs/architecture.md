# Architecture

StockPilot is a layered Java 17 application. The original `com.example.InventoryTracker` remains as a compatibility class; new work lives under `com.example.inventory`.

```mermaid
flowchart LR
  CLI[CLI / interactive shell] --> Services
  API[REST API + dashboard] --> Services
  Services[Inventory, catalog, alerts, reports, import/export] --> Repos[Repository interfaces]
  Repos --> Memory[In-memory]
  Repos --> JSON[JSON file]
  Repos --> SQLite[SQLite]
```

## Packages

| Package | Responsibility |
| --- | --- |
| `model` | Products, categories, suppliers, movements, alerts, domain exceptions |
| `repository` | Persistence contracts and memory/JSON/SQLite implementations |
| `service` | Catalog and inventory mutations, seed data |
| `alert` | Rule evaluation, acknowledge/snooze, console/log/webhook channels |
| `report` | Valuation, turnover, ABC, forecast |
| `io` | RFC 4180 CSV and JSON import/export |
| `cli` | Subcommands, tables, colors, exit codes |
| `web` | JDK `HttpServer` REST API and static dashboard |

## Original threshold rules

- `checkStockLevel(threshold)` is true when quantity on hand is **greater than or equal to** the threshold.
- `alertLowStock(threshold)` fires when quantity on hand is **strictly below** the threshold.

These rules are implemented on `Product` and `InventoryService` and covered by tests.

## Stock integrity

Every receive, issue, adjust, transfer, and return writes a `StockMovement`. Issues that would drive a location below zero are rejected unless backorders are enabled. Updates are serialized per product id.

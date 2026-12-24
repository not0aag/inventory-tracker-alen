# REST API

Base URL: `http://127.0.0.1:8080`

Errors use `{ "error", "message", "status" }`.

| Method | Path | Description |
| --- | --- | --- |
| GET | `/api/health` | Liveness and storage backend |
| GET | `/api/dashboard` | KPI cards, alerts, category totals, reorder suggestions |
| GET | `/api/products` | Search/filter/sort/page products |
| POST | `/api/products` | Create a product |
| GET | `/api/products/{idOrSku}` | Fetch one product |
| PUT | `/api/products/{idOrSku}` | Update catalog fields |
| DELETE | `/api/products/{idOrSku}` | Deactivate a product |
| POST | `/api/products/{idOrSku}/stock` | `receive`, `issue`, `adjust`, `return`, `transfer` |
| GET | `/api/categories` | List categories |
| POST | `/api/categories` | Create a category |
| GET | `/api/suppliers` | List suppliers |
| POST | `/api/suppliers` | Create a supplier |
| GET | `/api/movements` | Movement history, optional `sku` |
| GET | `/api/alerts` | Active alerts (`history=true` for all) |
| POST | `/api/alerts/{id}/ack` | Acknowledge an alert |
| POST | `/api/alerts/{id}/snooze` | Snooze an alert |
| GET | `/api/alerts/reorder` | Reorder suggestions |
| GET | `/api/reports/valuation` | Inventory valuation |
| GET | `/api/reports/turnover` | Turnover and movers |
| GET | `/api/reports/abc` | ABC classification |
| GET | `/api/reports/forecast` | Days of stock remaining |
| POST | `/api/seed` | Load demo data if the catalog is empty |

Stock issue that exceeds on-hand quantity returns **409**. Missing entities return **404**. Validation failures return **400**.

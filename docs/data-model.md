# Data model

## Product

| Field | Notes |
| --- | --- |
| `sku` | Unique, uppercase, 2–32 chars |
| `name` | Required |
| `unitPrice` / `costPrice` | `BigDecimal`, scale 2 |
| `quantityOnHand` | Sum of location balances |
| `reorderPoint` / `reorderQuantity` | Drive low-stock alerts and suggestions |
| `maxStock` | Optional overstock threshold |
| `stockByLocation` | Map of location code to quantity |
| `active` | Soft delete / deactivate |

## Category and supplier

Categories group products. Suppliers carry contact details and `leadTimeDays`, which feed reorder-point suggestions.

## StockMovement

Signed quantity, type (`RECEIVE`, `ISSUE`, `ADJUST`, `TRANSFER`, `RETURN`), location(s), reason, reference, actor, and timestamp.

## Alert

Type, severity, product, message, suggested reorder quantity, acknowledged flag, optional snooze timestamp.

## Storage

- **SQLite** (default): `schema_version` plus tables for each entity. Migrations run on open.
- **JSON**: single document written via temp file + rename.
- **Memory**: process-local maps for tests and throwaway demos.

# Changelog

## 1.0.0 — 2026-12-24

StockPilot replaces the original single-class inventory tracker with a full Java 17 inventory system.

- Preserved `InventoryTracker.checkStockLevel` (`stock >= threshold`) and `alertLowStock` (`stock < threshold`).
- Added products, categories, suppliers, multi-location stock, and a complete movement audit trail.
- Added SQLite, JSON, and in-memory storage with restart-safe persistence.
- Added low-stock, out-of-stock, overstock, and dead-stock alerts plus reorder suggestions.
- Added valuation, turnover, ABC, movement, and days-of-stock reports.
- Added CSV/JSON import and export with per-row errors and dry-run mode.
- Added a rich CLI, REST API, and dashboard.
- Added JUnit 5 tests, JaCoCo coverage enforcement, and GitHub Actions CI.

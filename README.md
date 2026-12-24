# StockPilot

Showcase-quality Java 17 inventory management, grown from the original `InventoryTracker` exercise.

StockPilot keeps the original stock-threshold rules and adds a real catalog, audit trail, alerts, reports, import/export, three storage backends, a rich CLI, and a lightweight dashboard.

![Java](https://img.shields.io/badge/Java-17%2B-orange)
![Build](https://img.shields.io/badge/build-Maven-blue)
![License](https://img.shields.io/badge/license-MIT-green)

## Features

- Products, categories, and suppliers with validation and soft deactivation
- Receive, issue, adjust, transfer, and return with a full `StockMovement` history
- Low-stock, out-of-stock, overstock, and dead-stock alerts, plus reorder suggestions
- Valuation, turnover, ABC classification, movement history, and days-of-stock forecasts
- CSV and JSON import/export with per-row errors and dry-run mode
- SQLite (default), JSON file, and in-memory storage
- Interactive CLI and scriptable subcommands with table output and exit codes
- REST API and a responsive dashboard (`stockpilot serve`)
- Original behavior preserved:
  - `checkStockLevel(threshold)` is true when stock **≥** threshold
  - `alertLowStock(threshold)` fires when stock **<** threshold

## Quick start

Requires Java 17+ and Maven 3.8+.

```bash
mvn -B verify
java -jar target/stockpilot-all.jar --demo seed
java -jar target/stockpilot-all.jar product list
java -jar target/stockpilot-all.jar alerts reorder
java -jar target/stockpilot-all.jar report valuation
java -jar target/stockpilot-all.jar serve --port 8080
```

Open [http://127.0.0.1:8080/](http://127.0.0.1:8080/) for the dashboard.

Without a fat JAR:

```bash
mvn -B -DskipTests package
java -cp target/stockpilot.jar com.example.inventory.cli.StockPilotCli --help
```

The shaded JAR is the easiest way to run every dependency, including SQLite.

## CLI

```
stockpilot [--storage sqlite|json|memory] [--data-dir DIR] [--no-color] [--demo] <command>
```

| Command | Purpose |
| --- | --- |
| `product add\|list\|show\|edit\|remove` | Catalog maintenance |
| `category add\|list\|remove` | Categories |
| `supplier add\|list\|deactivate` | Suppliers |
| `stock receive\|issue\|adjust\|transfer\|return\|history <sku>` | Stock changes |
| `alerts list\|ack\|snooze\|reorder\|check` | Alerts and original threshold checks |
| `report valuation\|turnover\|abc\|movements\|forecast` | Analytics (`--format table\|csv\|json`) |
| `import` / `export` | CSV or JSON files |
| `seed` | Load demo products, suppliers, and movements |
| `serve` | Start the API and dashboard |
| `interactive` | Menu shell (also the default with no args) |

Examples:

```bash
java -jar target/stockpilot-all.jar product add --sku USB-C-2M --name "USB-C Cable" --price 12.99 --cost 4.10 --qty 20 --reorder-point 8 --reorder-qty 16
java -jar target/stockpilot-all.jar stock issue USB-C-2M --qty 2 --reason "Sale" --ref SO-1001
java -jar target/stockpilot-all.jar alerts check USB-C-2M --threshold 10
java -jar target/stockpilot-all.jar export products --file products.csv
java -jar target/stockpilot-all.jar import products --file products.csv --dry-run
```

Exit codes: `0` success, `2` usage, `3` not found, `4` validation, `5` insufficient stock.

Colors honor `--no-color` and the `NO_COLOR` environment variable.

## Configuration

Defaults live in `src/main/resources/application.properties`. Override with a local `application.properties`, environment variables, or flags.

| Setting | Default | Flag / env |
| --- | --- | --- |
| Storage backend | `sqlite` | `--storage`, `STOCKPILOT_STORAGE` |
| Data directory | `./data` | `--data-dir`, `STOCKPILOT_DATA_DIR` |
| Backorders | `false` | `inventory.backorders-enabled` |
| Dead-stock window | `90` days | `alerts.dead-stock-days` |
| Webhook URL | empty | `alerts.webhook-url` |
| Server | `127.0.0.1:8080` | `--port` |

## Architecture

See [docs/architecture.md](docs/architecture.md), [docs/data-model.md](docs/data-model.md), and [docs/api.md](docs/api.md). Sample CLI output is in [docs/sample-output.md](docs/sample-output.md).

```
CLI / REST / dashboard
        │
        ▼
 services (inventory, alerts, reports, import/export)
        │
        ▼
 repositories → SQLite | JSON | memory
```

## Development

```bash
mvn -B test
mvn -B spotless:apply
mvn -B verify
```

`mvn verify` runs Spotless, JUnit 5, JaCoCo (80% line coverage), and builds `target/stockpilot-all.jar`.

CI runs the same verify goal on Java 17 and 21, with Windows and macOS smoke jobs. Dependency Review runs when the repository dependency graph is enabled.

## Docker

```bash
mvn -B -DskipTests package
docker build -t stockpilot .
docker run --rm -p 8080:8080 stockpilot
```

## License

MIT. See [LICENSE](LICENSE).

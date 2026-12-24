# Sample output

Generated from a seeded SQLite catalog.

## `stockpilot status`

```
StockPilot
Storage: sqlite
Products: 16
Units: 601
Inventory cost: 1513.35
Active alerts: 5
```

## `stockpilot product list --status LOW`

```
SKU        Name                Qty  ROP  Price  Loc   Status
---------  ------------------  ---  ---  -----  ----  ------
GLOVE-NIT  Nitrile Gloves      2    8    9.50   MAIN  LOW
HDMI-2.1   HDMI 2.1 Cable      5    10   18.50  MAIN  LOW
NOTE-A5    A5 Notebook         7    10   7.95   MAIN  LOW
PEN-BLUE   Blue Ballpoint Pen  18   20   4.20   MAIN  LOW
4 product(s)
```

## Original low-stock check

```
$ stockpilot alerts check PWR-65W --threshold 1
checkStockLevel(1) = false
Alert: Stock level is low! Current: 0
```

## Reorder suggestions

```
SKU        Name                On hand  Suggest  Lead  Reason
---------  ------------------  -------  -------  ----  -------------------------
HDMI-2.1   HDMI 2.1 Cable      5        25       5     At or below reorder point
PWR-65W    65W USB-C Charger   0        18       5     Out of stock
PEN-BLUE   Blue Ballpoint Pen  18       42       3     At or below reorder point
NOTE-A5    A5 Notebook         7        27       3     At or below reorder point
GLOVE-NIT  Nitrile Gloves      2        22       4     At or below reorder point
```

The dashboard (`stockpilot serve --demo`) shows the same KPIs, a searchable product table, alerts, and stock-by-category bars.

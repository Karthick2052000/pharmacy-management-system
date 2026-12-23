# Online Pharmacy Management System

A secure web application to manage **prescription processing** and **pharmaceutical inventory**, with automated
**Selenium** UI tests and a **Power BI** dashboard fed by CSV exports.

**Stack:** Java 17, Spring Boot 3, Spring Security (BCrypt, roles), Spring Data JPA, Thymeleaf, H2 / MySQL,
JUnit 5, Selenium 4, Power BI.

## Features
- Login with roles: `ADMIN` (everything, can delete medicines) and `PHARMACIST` (no delete)
- Medicine inventory: add / edit / search / delete, validation, low-stock and expiry alerts
- Prescriptions: create (up to 3 medicines), dispense, reject
- Business rules when dispensing: blocks expired medicine, blocks insufficient stock, reduces stock, records who dispensed, cannot be dispensed twice
- Dashboard: medicines, low stock, expiring in 60 days, pending/dispensed prescriptions, revenue
- Power BI export: 3 CSV files written at startup, nightly at 01:00 and on demand (Reports page)
- Demo data: 13 medicines + 150 prescriptions over the last 90 days

## Run the application
```
mvn spring-boot:run
```
Open http://localhost:8080 and log in:

| Role | Username | Password |
|------|----------|----------|
| Admin | admin | admin123 |
| Pharmacist | pharmacist | pharma123 |

Database: file-based H2 in `./data` (nothing to install). To use MySQL:
```
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
```
(edit user/password in `application-mysql.properties`).

## Run the tests (Selenium + service tests)
Requires Google Chrome. Selenium Manager downloads the driver automatically.
```
mvn clean test                    # headless
mvn clean test -Dheadless=false   # watch Chrome run
```
- `PharmacyUiTest` - 12 Selenium tests (login, access control, add/search/delete medicine, validation, dispense, reject, low stock, CSV export)
- `PrescriptionServiceTest` - 5 service tests (stock reduction, insufficient stock, expired medicine, empty prescription, double dispense)
- Every test result is appended to `results/test_results.csv` -> run the tests several times to build history for the QA dashboard.

## Power BI dashboards

### Files
| File | Folder | Content |
|------|--------|---------|
| inventory.csv | `powerbi-exports/` | one row per medicine (stock, expiry, status, stock value) |
| prescriptions.csv | `powerbi-exports/` | one row per prescription (status, patient, doctor, total) |
| prescription_items.csv | `powerbi-exports/` | one row per prescription line (medicine, qty, price) |
| test_results.csv | `results/` | one row per automated test run |

### Load
Home -> Get Data -> Text/CSV for each file (or Get Data -> Folder for `powerbi-exports`). Click **Transform Data** and check:
`created_date` and `expiry_date` = Date, price/amount columns = Fixed decimal number, quantity = Whole number.

### Model
- `prescription_items[prescription_id]` -> `prescriptions[prescription_id]` (many-to-one)
- `prescription_items[medicine_id]` -> `inventory[medicine_id]` (many-to-one)
- Create a Date table: `Calendar = CALENDAR(MIN(prescriptions[created_date]), MAX(prescriptions[created_date]))` and relate `Calendar[Date]` -> `prescriptions[created_date]`.

### DAX measures
```
Total Revenue = CALCULATE(SUM(prescriptions[total_amount]), prescriptions[status] = "DISPENSED")
Prescriptions = COUNTROWS(prescriptions)
Dispensed = CALCULATE([Prescriptions], prescriptions[status] = "DISPENSED")
Rejected = CALCULATE([Prescriptions], prescriptions[status] = "REJECTED")
Dispense Rate % = DIVIDE([Dispensed], [Prescriptions])
Avg Order Value = DIVIDE([Total Revenue], [Dispensed])
Units Dispensed = CALCULATE(SUM(prescription_items[quantity]), prescription_items[status] = "DISPENSED")
Low Stock Items = CALCULATE(COUNTROWS(inventory), inventory[stock_status] = "Low Stock")
Expiring 60d = CALCULATE(COUNTROWS(inventory), inventory[days_to_expiry] >= 0, inventory[days_to_expiry] <= 60)
Inventory Value = SUM(inventory[stock_value])
```
QA page (`test_results.csv`):
```
Tests = COUNTROWS(test_results)
Pass Rate % = DIVIDE(CALCULATE([Tests], test_results[status] = "PASS"), [Tests])
```

### Report pages
1. **Pharmacy Operations** - cards: Total Revenue, Prescriptions, Dispense Rate %, Avg Order Value; line chart revenue by `Calendar[Date]` (month); bar chart top medicines by Units Dispensed; donut of prescription status; slicers for doctor and category.
2. **Inventory** - cards: Inventory Value, Low Stock Items, Expiring 60d; table of low-stock medicines (filter `stock_status` = Low Stock); bar chart of stock by category; table sorted by `days_to_expiry`.
3. **QA Automation** - cards: Tests, Pass Rate %; donut by `status`; bar of average `duration_ms` by `test_name`; line chart of tests by `run_date` with `status` legend; table of failures with `error_message`; slicer on `test_type` and `run_id`.

Refresh after using the app or running tests: Home -> Refresh.

## Project structure
```
src/main/java/com/karthick/pharmacy/
  model/        AppUser, Medicine, Prescription, PrescriptionItem, PrescriptionStatus
  repository/   Spring Data JPA repositories
  service/      PrescriptionService (business rules), ReportService (CSV export)
  controller/   Dashboard, Medicine, Prescription, Report, Auth controllers
  config/       SecurityConfig, DataSeeder
src/main/resources/templates/   Thymeleaf pages
src/test/java/.../ui/PharmacyUiTest.java          Selenium tests
src/test/java/.../service/PrescriptionServiceTest.java
src/test/java/.../support/CsvResultExtension.java  writes results/test_results.csv
```

# Payfield

Local payroll preview for synthetic data. Work mode and pay basis belong to the employee. Attendance is unique per employee and day. Leave decisions are final and an approved day cannot also be present.

## Run locally

Use JDK 17 and Node 24. In separate PowerShell terminals from this folder run

```powershell
Set-Location backend
.\mvnw.cmd spring-boot:run
```

```powershell
Set-Location frontend
npm.cmd ci
npm.cmd run dev
```

Open http://127.0.0.1:5173. The local profile stores H2 files in backend/data. The app starts empty. Add a fictional employee at ₹30,000 monthly, mark a day present, and check the same month for ₹1,000 gross. Leave is single-day and unpaid. Monthly gross uses amount × present days / 30, daily gross uses rate × present days. Round once to two decimals. This preview has no taxes, pay history or finalization.

## PostgreSQL

Set DB_PASSWORD in an untracked .env at the root, then run `docker compose up --build` and open http://127.0.0.1:8088. This uses an independent PostgreSQL volume. Keep this build local until authentication and authorization are implemented.

## Layout and checks

Backend packages under com.payroll and pages under frontend/src/features follow business capabilities. Shared UI lives under frontend/src/shared. The API owns attendance and leave conflicts. The database locks the employee during conflicting writes. Payroll is a read-only projection.

Run `./mvnw verify` in backend and `npm run build` in frontend. Local Actuator health and Prometheus metrics use port 9091 under /actuator. GitHub Actions also checks the Compose deployment.

| Method | Endpoint |
|---|---|
| GET, POST | /api/employees |
| GET | /api/attendance?date=YYYY-MM-DD |
| PUT | /api/attendance/{employeeId}?date=YYYY-MM-DD&status=PRESENT |
| GET, POST | /api/leaves (POST takes employeeId and date query parameters) |
| PATCH | /api/leaves/{id}?decision=APPROVED |
| GET | /api/payroll?month=YYYY-MM |

POST employee JSON example

```json
{"name":"Demo Employee","workMode":"OFFICE","salaryType":"MONTHLY","amount":30000}
```

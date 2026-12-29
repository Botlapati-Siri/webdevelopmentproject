# Smart Inventory and Warehouse Management System

React frontend and Spring Boot backend for inventory, purchasing, warehouse stock, notifications, transfers, audit logs, and analytics.

## Requirements

- Windows 10/11
- Java 17 JDK
- Apache Maven 3.9+
- Node.js 18+ and npm
- MySQL 8.0
- VS Code

This project does not require Docker.

## Verified local versions

```powershell
java -version
mvn -version
node -v
npm -v
```

## MySQL setup

1. Start the `MySQL80` Windows service.
2. Open MySQL Client or MySQL Workbench.
3. Run [database/setup-mysql.sql](database/setup-mysql.sql).
4. Set a real password for the `iwms_app` account before running it.

Set environment variables in PowerShell:

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/iwms_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:DB_USERNAME = "iwms_app"
$env:DB_PASSWORD = "ChangeMe_IWMS_2026"
$env:CORS_ALLOWED_ORIGIN = "http://localhost:5173"
```

Alternative: use your existing MySQL account and replace `DB_USERNAME` and `DB_PASSWORD`. Spring updates the schema with `spring.jpa.hibernate.ddl-auto=update` and does not drop existing tables or data.

## Backend

From the project root:

```powershell
cd backend
mvn clean test
mvn spring-boot:run
```

Backend URL:

- API: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

If using local H2 only for a build/test environment:

```powershell
mvn 'spring-boot:run' '-Dspring-boot.run.profiles=local'
```

The H2 profile also uses port 8080.

Port 8080 must be free before starting IWMS. Jenkins or another Java service can occupy this port.
On this computer, stop the Jenkins service with an elevated PowerShell before starting IWMS:

```powershell
Stop-Service -Name Jenkins -Force
```

## Frontend

From the project root:

```powershell
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`.

Important: open `http://localhost:5173` for the React application. The Spring Boot API is fixed to port 8080.

`npm run dev` is the correct Vite startup command. `npm start` is not required.

If the backend uses a host other than `localhost:8080`, create `frontend/.env.local`:

```text
VITE_API_BASE_URL=http://localhost:8080
```

## Development credentials

| Username | Password | Role |
|---|---|---|
| admin | admin123 | Admin |
| manager | manager123 | Warehouse Manager |
| staff | staff123 | Warehouse Staff |

## VS Code

Open [IWMS.code-workspace](../IWMS.code-workspace). VS Code tasks are available under `Tasks: Run Task`:

- `IWMS: Clean and rebuild backend`
- `IWMS: Build frontend`

## Docker-free services

Redis and RabbitMQ dependencies are excluded by default. The application uses database persistence and in-app/SSE notifications without Docker.

## Docker option

Docker is optional. To run the complete application with Docker Compose:

```powershell
cd "C:\Users\HP\Downloads\Inventory-and-Warehouse-Management-System-main\Inventory-and-Warehouse-Management-System-main"
docker compose config
docker compose up --build
```

Docker URLs:

- React frontend: `http://localhost:5173`
- Spring Boot API: `http://localhost:8080`
- MySQL: `localhost:3306`

The Compose setup creates an isolated `iwms_mysql_data` volume. Existing Docker volumes are preserved unless removed explicitly with `docker compose down -v`.

## Automated case-study test

```powershell
cd backend
mvn test -Dtest=P101WorkflowTest
```

This test verifies the Wireless Mouse P101 flow: seed stock 10, create purchase order for 90, approve, receive, stock 100, and resolve the low-stock alert.

## QR codes

Authenticated users can open:

```text
http://localhost:8080/api/products/{id}/qr
```

This returns a generated PNG QR code containing the IWMS product SKU and barcode.

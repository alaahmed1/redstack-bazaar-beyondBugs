# BeyondBugs · RedStack Bazaar

BeyondBugs is a Spring Boot REST API for a multi-vendor marketplace. The API runs locally with Java 17, and Oracle Database Free runs in Docker.

## Prerequisites

Install Git, a Java 17 JDK, and Docker Desktop. Start Docker Desktop and wait for its Linux engine to run. Use the Maven Wrapper included in the repo.

## First-time setup

### 1. Clone the repo

```powershell
git clone https://github.com/alaahmed1/redstack-bazaar-beyondBugs.git
cd redstack-bazaar-beyondBugs
```

If you already cloned it, open PowerShell at the repo root, where `docker-compose.yaml` is located, and pull the latest `main`.

```powershell
git switch main
git pull --ff-only
```

### 2. Create your local `.env`

From the repo root, copy the template once:

```powershell
Copy-Item .\bazaar\.env.example .\bazaar\.env
notepad .\bazaar\.env
```

If you already have a `.env`, open that file directly so you keep your existing values.

| Variable | What goes in it |
|---|---|
| `DB_URL` | `jdbc:oracle:thin:@//localhost:1521/FREEPDB1` for the default local setup. |
| `DB_USERNAME` | The Oracle user the API connects as. Keep the name in the template or choose your own before first startup. |
| `DB_PASSWORD` | A local password for the Oracle application user. Replace the placeholder before first startup. |
| `ORACLE_ADMIN_PASSWORD` | A separate local password for Oracle’s administrator account. Compose requires this for initialization. |
| `ADMIN_EMAIL` | The email for the first BeyondBugs admin account. This is used by the application’s account setup. |
| `ADMIN_PASSWORD` | The initial BeyondBugs admin password. The application’s account setup stores its BCrypt hash in Oracle. |

`ADMIN_EMAIL` and `ADMIN_PASSWORD` can stay commented out while you’re only setting up the database and starter app. The account feature uses them when it seeds the first admin. These values are separate from the Oracle database credentials.

Commit `.env.example` with placeholders. Keep your real `.env` local. Verify the ignore rule from the repo root:

```powershell
git check-ignore -v -- bazaar/.env
```

You should see the rule from `bazaar/.gitignore`. Oracle creates the database users when it initializes the named volume. Editing the passwords in `.env` afterward does not change the passwords in an existing database.

### 3. Pull the Oracle image and start the database

Run these commands from the **repo root**:

```powershell
docker compose --env-file .\bazaar\.env config --quiet
docker compose --env-file .\bazaar\.env pull db
docker compose --env-file .\bazaar\.env up -d
docker compose --env-file .\bazaar\.env ps
```

`pull db` downloads the `gvenzl/oracle-free:23-slim-faststart` image. Wait for `db` to show **healthy**. If it still shows **starting**, follow the logs:

```powershell
docker compose --env-file .\bazaar\.env logs -f db
```

When you see `DATABASE IS READY TO USE!`, press `Ctrl+C` to exit the log view. Oracle will keep running.

### 4. Start the API

Go into the **inner `bazaar` folder** and run:

```powershell
cd .\bazaar
.\mvnw.cmd spring-boot:run
```

Run Maven from this folder so Spring Boot can load `.env`. Look for `Started BazaarApplication` without a datasource error. The API uses port `8080` by default.

### 5. Stop the local setup

Press `Ctrl+C` in the Maven terminal to stop Spring Boot. To stop Oracle, run this from the **repo root**:

```powershell
docker compose --env-file .\bazaar\.env down
```

The named volume keeps your database data between runs.

## Project structure

```text
.
├── README.md
├── docker-compose.yaml
└── bazaar/
    ├── .env.example
    ├── .env                         Local file, ignored by Git
    ├── pom.xml
    ├── mvnw.cmd
    └── src/
        ├── main/
        │   ├── java/com/redstack/bazaar/
        │   │   ├── BazaarApplication.java
        │   │   ├── config/
        │   │   ├── controller/
        │   │   ├── dto/
        │   │   ├── entity/
        │   │   ├── repository/
        │   │   └── service/
        │   └── resources/
        │       └── application.properties
        └── test/java/com/redstack/bazaar/
```

| Package | What belongs here |
|---|---|
| `config` | Spring configuration, such as `SecurityConfig` for HTTP Basic and route access. |
| `controller` | HTTP endpoints. Receive requests, call services, and return responses. |
| `dto` | Classes that define the JSON the API accepts and returns. |
| `entity` | JPA classes that map to Oracle tables, such as products and orders. |
| `repository` | Spring Data interfaces and database queries. |
| `service` | Business logic, such as validating orders, updating stock, and calculating invoices. |

Create each package as you add its first class. Keep Java tests under `src/test/java`.

## Git workflow

Create a branch for each issue, such as `feature/3-product-catalog`. Push your branch and open a PR into `main`. Add `Closes #3` to the PR description when it completes that issue, and ask a teammate to review it before merging.
# Beyond Bazaar

## Description

Beyond Bazaar is an online marketplace where many vendors sell their products in one shop. It was built by team **BeyondBugs** for the RedStack Bazaar project.

## Features

- **Customers:** browse and search products, add them to a cart, check out, and download invoices.
- **Vendors:** sign up, add and edit their own products, and see their orders.
- **Staff:** update order status and add stock with a barcode scanner.
- **Admins:** approve or block vendors, manage products, and view sales reports.
- **Invoices:** worked out automatically, with category fees and 5% VAT, in Omani rials (OMR).

## Technologies Used

| Part | Technologies |
|---|---|
| Web app | React, Vite, Mantine |
| API | Java 17, Spring Boot, Spring Security |
| Database | Oracle Database (runs in Docker) |
| Testing | JUnit, GitHub Actions |

## Project Structure

```text
bazaar/               Backend API (Spring Boot)
frontend/             Web app (React)
docs/                 Postman collection for the API
docker-compose.yaml   Starts the Oracle database
```

## Installation and Setup

Install these first:

- [Git](https://git-scm.com/)
- [Java 17](https://adoptium.net/)
- [Node.js](https://nodejs.org/)
- [Docker Desktop](https://www.docker.com/products/docker-desktop/)

Then download the project:

```
git clone https://github.com/alaahmed1/redstack-bazaar-beyondBugs.git
cd redstack-bazaar-beyondBugs
```

## Environment Configuration

Copy `bazaar/.env.example` to a new file called `bazaar/.env`, then replace every `CHANGE_ME` value with your own.

| Setting | What it is |
|---|---|
| `DB_USERNAME`, `DB_PASSWORD` | The database user for the app |
| `ORACLE_ADMIN_PASSWORD` | The database administrator password |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | The first admin account for the website |
| `DEMO_DATA_ENABLED` | Set to `true` to add sample products and accounts |

Never commit `bazaar/.env`, because it holds your passwords. Git already ignores it.

## How to Run

1. **Start the database.** Open Docker Desktop, then run this from the project folder:
   ```
   docker compose --env-file bazaar/.env up -d
   ```
2. **Start the API.** In the `bazaar` folder, run:
   ```
   mvnw spring-boot:run
   ```
3. **Start the web app.** In the `frontend` folder, run:
   ```
   npm install
   npm run dev
   ```
4. Open **http://localhost:5173**.

With `DEMO_DATA_ENABLED=true`, you can sign in as `demo.staff@bazaar.test`, `demo.customer@bazaar.test` or `demo.vendor.approved@bazaar.test`, using the passwords from your `.env`.

## API Documentation

While the API is running, open **http://localhost:8080/docs** to see every endpoint and try it out.

You can also import [`docs/BeyondBugs.postman_collection.json`](docs/BeyondBugs.postman_collection.json) into Postman.

## Screenshots

**Home page**

![Home page](docs/images/home.png)

**Shop by category**

![Shop by category](docs/images/categories.png)

**Catalog**

![Catalog](docs/images/catalog.png)

**Sign in**

![Sign in](docs/images/sign-in.png)

**My orders**

![My orders](docs/images/my-orders.png)

**My account**

![My account](docs/images/account.png)

## License

This project was made for educational purposes. No open-source license has been chosen yet.

## Contributors

Team **BeyondBugs**:

- Alaa Al Rashdi
- Almuatsam Alfarsi
- Reham Al Barwani
- Essam Alfoori
- Noor Al Abri


## Scanner Decoding Rules

`GET /api/scanner/decode?input=...` is public. Each letter `a`-`y` is 1-25 and `_` is 0. A `z` is 26 and means "keep adding the next character", so `zb` is 28.

**Input ending in `z` (for example `az`, `dz`) is rejected.** The last `z` has no character after it, so the number is incomplete. The API returns `400` with the message `Incomplete encoded number`. A missing `?input=` also returns `400` in the same error format.

## Design Notes

- Orders and invoices store the customer e-mail, and order lines store the product and vendor ids as plain values instead of database links. An order is a record of what happened at purchase time. It must stay unchanged when a product is edited or removed or an account is deleted, so lines keep their own name, price and fee.
- Scans store the username and a product reference for the same reason: the audit trail must survive later changes.
- Admins can place orders and see their own orders, like customers.
- `GET /api/admin/users` lists all accounts, and `GET /api/admin/orders` lists all orders.

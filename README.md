# RedStack Bazaar — Merge and Prey

RedStack Bazaar is our marketplace API built with Spring Boot 4 and Oracle Database Free.

[Local setup](#local-setup) · [API and sign-in](#api-and-sign-in) · [Testing and logs](#testing-and-logs) · [Team workflow](#team-workflow)

## Local setup

### 1. Open the project

Clone the repo and open `pom.xml` in IntelliJ as a Maven project. Set the Project SDK to **JDK 17** and start **Docker Desktop**.

### 2. Create your `.env` file

Copy the `.env` template from our team Slack channel into a file named `.env` next to `pom.xml`. Keep `APP_USER=bazaar` and fill in your own local passwords for `APP_USER_PASSWORD` and `ORACLE_PASSWORD`. Git ignores `.env`.

| Variable | Purpose |
|---|---|
| `DB_URL` | Oracle JDBC URL, for example `jdbc:oracle:thin:@localhost:1521/FREEPDB1`. |
| `APP_USER`, `APP_USER_PASSWORD` | Database credentials used by the API. |
| `ORACLE_PASSWORD` | Oracle container administrator password. |
| `SEED_DEMO_DATA` | Enables demo seeding. Set it to `false` to disable seeding. |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Credentials for the administrator created by the seeder. |
| `DEMO_PASSWORD` | Password used for seeded demo accounts. |

### 3. Start Oracle

Run these commands from the project root:

```powershell
docker compose up -d
docker compose ps
```

Wait until `db` shows `healthy`. To watch Oracle start up, run `docker compose logs -f db`.

### 4. Start the app

Run `MergeAndPreyApplication` in IntelliJ. If you have Maven installed, you can also run this from the project root:

```powershell
mvn spring-boot:run
```

The app runs on [localhost:8080](http://localhost:8080). Check the console for `Started MergeAndPreyApplication` to confirm startup.

When you're done, stop the app and run `docker compose down`. Your local Oracle data stays in the Docker volume.

## Storefront

Start Oracle and the Spring Boot app using the local setup above, then open [the storefront](http://localhost:8080/). Spring serves the page and API from the same origin, so the page uses the API on whichever host and port served it.

1. Choose **Sign up** to create a customer account, or sign in with an existing one. With demo seeding enabled, use `demo.customer@redstack.om` and the value of `DEMO_PASSWORD` from your local `.env`. Vendor signup also asks for a shop name and creates the shop in **Pending** status.
2. Add products to your basket and choose **Place order**.
3. Select **Download invoice** in the order confirmation.

The page verifies the account with `GET /api/me` and keeps the HTTP Basic credentials in page memory until sign-out or refresh.

Select **Profile** while signed in as a customer to see account details and order history.

Sign in as staff to open **Staff tools**. Search for a product and select it from the results, or choose **Scan stock** in the catalog. Search saved scans by barcode sequence or date, or choose an active order to update its status.

Sign in as a vendor to open **Vendor tools**. Once your shop is approved, add, edit, or delete your products. **Orders for your shop** shows the items you sell in each order. If an admin just approved your shop, use **Refresh** in **Your products** to update your access.

Sign in with an admin account to open **Administration**. Search and select users, vendor shops, and orders from the lists. Only customer and vendor accounts without dependent records can be deleted. Use **Orders** to record a payment or another valid status change. The sales reports count paid, shipped, and delivered orders.

## API and sign-in

Open [Swagger UI](http://localhost:8080/docs) or the [OpenAPI JSON](http://localhost:8080/v3/api-docs) without signing in.

1. Sign up at `POST /api/auth/signup` or use a seeded account.
2. For protected routes, select **Basic Auth** and use the account email as the username.
3. Call `GET /api/me` to verify your credentials and role.

### Endpoints

| Area | Routes |
|---|---|
| Accounts | `POST /api/auth/signup`, `GET /api/me` |
| Products | `POST /api/products`, `GET /api/products/{id}`, `PUT /api/products/{id}`, `DELETE /api/products/{id}` |
| Orders | `POST /api/orders`, `GET /api/orders`, `GET /api/orders/{orderId}` |
| Invoices | `GET /api/invoices/{id}/download` |
| Barcode decoder | `GET /api/scanner/decode?input=abbcc` |
| Inventory scans | `POST /api/inventory/scans`, `GET /api/inventory/scans`, `GET /api/inventory/scans/{scanId}`, `PATCH /api/inventory/scans/{scanId}`, `DELETE /api/inventory/scans` |
| Administration | `PATCH /api/admin/users/{id}/role`, `PATCH /api/admin/vendors/{id}/status` |
| Reports | `GET /api/admin/reports/top-products`, `GET /api/admin/reports/revenue-by-vendor`, `GET /api/admin/reports/revenue-by-category`, `GET /api/admin/reports/low-stock` |

### Error responses

API errors contain `status`, `message`, `path`, and `fieldErrors`. Request validation adds messages under the affected field names.

```json
{
  "status": 401,
  "message": "Login required",
  "path": "/api/me",
  "fieldErrors": {}
}
```

## Testing and logs

### Maven

Keep Oracle running, then run `mvn test` from the project root or run the tests from IntelliJ.

### Postman

1. Import the [Postman collection](postman/redstack-bazaar.postman_collection.json).
2. Set `baseUrl` to `http://localhost:8080`. Set `username` and `password` to an existing **customer** account in your local Postman environment.
3. Run **Check signed-in account** before the duplicate signup check. The collection also checks Swagger, barcode decoding, and the response format for `400`, `401`, `403`, and `409`.

### Logs

Logback writes to the console and to `logs/merge-and-prey.log`. The file rolls daily, with up to seven days of history.

## Team workflow

### Branches and tickets

- Work on your own feature branch. Use `feature/<ticket-id>-<your-name>-<ticket-name>` with the GitHub issue number and a short, lowercase name with hyphens. Example: `feature/12-haitham-barcode-decoder`.
- Start each ticket from the latest `main`. Push your feature branch and merge into `main` through a PR.

```powershell
git checkout main
git pull --ff-only
git checkout -b feature/12-haitham-barcode-decoder
```

### Java and project structure

- Use **camelCase** for variables, fields, and methods, like `customerService`, `stockQuantity`, and `findCustomerById`. Use **PascalCase** for classes and interfaces, like `CustomerService`, and **UPPER_SNAKE_CASE** for constants and enum values, like `MAX_STOCK` and `PENDING`.
- Use lowercase package names for new packages. Keep controllers, services, and repositories in their own packages. Controllers handle HTTP, services handle business logic, and repositories handle database access.
- Use private fields annotated with `@Autowired` for Spring dependencies. Keep request and response DTOs in the `dto` package.
- Put tests under `src/test/java` in the same package as the code they cover. Use JDK 17 and run `mvn test` before asking for review.
- Keep `.env`, passwords, and generated build files such as `target/` out of commits.

Workflow and Java conventions adapted from the [RedStack training repo](https://github.com/CodelineAtyab/RedStackExperimentProject).

### Pull requests

1. **Use your ticket branch.** Open the PR from `feature/<ticket-id>-<ticket-name>` into `main`.
2. **Keep the PR focused.** Open one PR per issue or small piece of work. Check **Files changed** for unrelated edits, `.env`, or generated files before asking for review.
3. **Use a clear title.** Example: `Add validation for warehouse barcode scans`. Link the issue in the description. Use `Closes #12` if merging the PR completes that issue.
4. **Explain what changed and how you tested it.** Include the test result. For an API change, give the request method, path, and expected response so a teammate can repeat the check in Postman.
5. **Ask a teammate to review.** Move the ticket to **Ready for Review** if it’s on the project board. Address the feedback and get at least one approval before squash-merging.

Copy this when opening a PR:

```markdown
## What changed and why?
- Describe the change and the problem it solves.

## How did I test it?
- List the tests or Postman requests you ran and what happened.

## Issue
- Closes #<issue number>

## AI help (if used)
- Briefly say what it helped with.
```

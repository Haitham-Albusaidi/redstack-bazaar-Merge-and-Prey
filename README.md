# redstack-bazaar-Merge-and-Prey

RedStack Bazaar is our marketplace API built with Spring Boot 4 and Oracle Database Free.

## Setup

### 1. Open the project

Clone the repo and open `pom.xml` in IntelliJ as a Maven project. Set the Project SDK to **JDK 17** and start **Docker Desktop**.

### 2. Create your `.env` file

Copy the `.env` template from our team Slack channel into a file named `.env` next to `pom.xml`. Keep `APP_USER=bazaar` and fill in your own local passwords for `APP_USER_PASSWORD` and `ORACLE_PASSWORD`. Git ignores `.env`.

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

### 5. Run the tests

Keep Oracle running, then run `mvn test` or run the tests from IntelliJ.

When you're done, stop the app and run `docker compose down`. Your local Oracle data stays in the Docker volume.

## Team rules

### Branches and tickets

- Work on your own feature branch. Use `feature/<ticket-id>-<your-name>-<ticket-name>` with the GitHub issue number and a short, lowercase name with hyphens. Example: `feature/12-haitham-barcode-decoder`.
- Start each ticket from the latest `main`. Push your feature branch and merge into `main` through a PR.

```powershell
git checkout main
git pull 
git checkout -b feature/12-haitham-barcode-decoder
```

### Java and project structure

- Use **camelCase** for variables, fields, and methods, like `customerService`, `stockQuantity`, and `findCustomerById`. Use **PascalCase** for classes and interfaces, like `CustomerService`, and **UPPER_SNAKE_CASE** for constants and enum values, like `MAX_STOCK` and `PENDING`.
- Use lowercase package names for new packages. Keep controllers, services, and repositories in their own packages. Controllers handle HTTP, services handle business logic, and repositories handle database access.
- Use constructor injection for Spring dependencies. Keep request and response DTOs in the `dto` package.
- Put tests under `src/test/java` in the same package as the code they cover. Use JDK 17 and run `mvn test` before asking for review.
- Keep `.env`, passwords, and generated build files such as `target/` out of commits.

Workflow and Java conventions adapted from the [RedStack training repo](https://github.com/CodelineAtyab/RedStackExperimentProject).

## How to make a good PR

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

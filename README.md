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

## How to make a good PR

1. **Create a feature branch from `main`.** Name it after the issue and what you're doing, like `feature/12-barcode-decoder`.
2. **Keep the PR focused.** Open one PR per issue or small piece of work. Check **Files changed** for unrelated edits, `.env`, or generated files before asking for review.
3. **Use a clear title.** Example: `Add validation for warehouse barcode scans`. Link the issue in the description. Use `Closes #12` if merging the PR completes that issue.
4. **Explain what changed and how you tested it.** Include the test result. For an API change, give the request method, path, and expected response so a teammate can repeat the check in Postman.
5. **Ask a teammate to review.** Open the PR into `main`, address the feedback, and get at least one approval before merging.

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

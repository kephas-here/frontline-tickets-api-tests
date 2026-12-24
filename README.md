# Frontline Tickets API tests

Automated tests for the ticket-claiming API in [kephas-here/frontline-tickets](https://github.com/kephas-here/frontline-tickets). They run on every push and fail the build if a retried claim can issue a second ticket, a sold-out ticket type can be oversold, or an endpoint in scope stops behaving as expected.

**Latest report:** <https://kephas-here.github.io/frontline-tickets-api-tests/>

## What is tested

| Method | Path | What it does |
| --- | --- | --- |
| POST | `/api/events/{eventId}/ticket-types/{ticketTypeId}/claims` | Claim one ticket |
| GET | `/api/events/{eventId}/ticket-types/{ticketTypeId}/claims/{claimId}` | Fetch one claim |
| POST | `/api/events/{eventId}/ticket-types/{ticketTypeId}/claims/{claimId}/cancel` | Cancel a claim and give the ticket back |
| PUT | `/api/events/{eventId}/ticket-types/{id}` | Change a ticket type |
| DELETE | `/api/events/{eventId}/ticket-types/{id}` | Remove a ticket type |

The first three were added in the Spring Web Fundamentals lab and are the focus. The other two are included because capacity and removal decide whether a claim can succeed. The remaining event and ticket type endpoints are used only to set up data and confirm changes.

[docs/TEST_PLAN.md](docs/TEST_PLAN.md) lists all 34 test cases with their data and expected results. They run as 42 tests, because TC-CL-13, TC-CL-22 and TC-CA-04 repeat with different inputs.

## The two most important tests

| Guarantee | Test |
| --- | --- |
| A retried claim never issues a second ticket | TC-CL-02, `ClaimRetryTest.retryDoesNotUseASecondTicket` |
| A sold-out ticket type is refused | TC-CL-03, `ClaimSoldOutTest.soldOutTicketTypeIsRefused` |

`ClaimConcurrencyTest` repeats both checks with 20 requests sent at the same moment.

## Where the API comes from

The API is not copied into this repository. The tests only send it HTTP requests, so all they need is its address, which they read from the `BASE_URL` environment variable (default `http://localhost:8080`). The pipeline downloads the API from its own repository on each run and never changes it.

## Running the tests

### With Maven

Needs JDK 21 or newer and Maven 3.9.

1. Start the API from its own folder:

   ```bash
   git clone https://github.com/kephas-here/frontline-tickets
   cd frontline-tickets
   mvn spring-boot:run
   ```

2. In a second terminal, run the tests from this folder:

   ```bash
   mvn clean verify
   ```

The report is written to `target/allure-report/index.html`, even when tests fail. If every test fails with "Connection refused", the API is not running.

While working on other tests, leave out the slower race tests with `mvn clean verify -DexcludedGroups=race`. The pipeline always runs them.

To test an API at another address, set `BASE_URL` first.

Bash:

```bash
BASE_URL=http://localhost:9090 mvn clean verify
```

PowerShell:

```powershell
$env:BASE_URL = "http://localhost:9090"; mvn clean verify
```

### With Docker

Needs Docker with Compose. The API must be cloned into a folder named `api`, which Git ignores.

```bash
git clone https://github.com/kephas-here/frontline-tickets api
docker compose up --build --exit-code-from tests
docker compose cp tests:/suite/target/allure-report ./allure-report
```

The last command copies the report to `allure-report/index.html`.

### With Postman

The collection in [postman/](postman) covers the same endpoints with 19 requests, for exploring the API by hand. The pipeline does not run it.

1. Start the API as described under "With Maven".
2. In Postman, choose **Import** and select both files in the `postman` folder.
3. Select the **Frontline Tickets local** environment. To use another address, change its `baseUrl`.
4. Open the **Frontline Tickets claims** collection and choose **Run**. Keep the requests in order, because the first ones save the ids that later ones use.

Each request checks the status and the response body, and its description names the matching test case.

## Pipeline

[.github/workflows/api-tests.yml](.github/workflows/api-tests.yml) runs on every push, every night at 05:00 UTC, and on demand from the Actions tab. The nightly run is there because a change to the API does not trigger this repository.

Each run:

1. Downloads this repository and the `main` branch of the API.
2. Builds both images, starts the API and runs the tests against it.
3. Fails if any test fails.
4. Shows the test counts and the API commit on the run page.
5. Uploads the `api-test-results` artifact: the Allure report, the raw results and the API log.
6. On `main`, publishes the report to the link at the top of this page.

Steps 4 to 6 also happen when tests fail.

## Do the tests catch real faults?

To check, I ran the suite against three copies of the API, each with one fault added. [docs/RATIONALE.md](docs/RATIONALE.md#checking-the-tests-with-broken-copies-of-the-api) shows the exact changes, so the check can be repeated.

| Fault added to the API | Result |
| --- | --- |
| Every retry is treated as a new purchase | 9 tests failed, including TC-CL-02 and TC-CL-04 |
| The sold-out check is removed | 5 tests failed, including TC-CL-03 and TC-CL-05 |
| The lock that stops two buyers taking the last ticket is removed | TC-CL-05 failed in 5 runs out of 5 |

TC-CL-05 first tried the last-ticket race once and missed the third fault. About 1 round in 6 exposed it, so the test now runs 30 rounds.

## Project layout

```
.github/workflows/api-tests.yml   the pipeline
docker/api.Dockerfile             builds the API image from its own repository
docker-compose.yml                starts the API, then runs the tests against it
Dockerfile                        packages the test suite
docs/TEST_PLAN.md                 scope, test cases and expected results
docs/RATIONALE.md                 the reasons behind the design
postman/                          Postman collection and local environment
pom.xml                           pinned library and plugin versions
sample-report/                    a sample Allure report from the pipeline
src/test/java/com/amalitech/frontline/
  claims/                         claiming, retrying, selling out, fetching and cancelling
  tickettypes/                    changing and removing a ticket type
  support/                        requests, expected responses and test data
src/test/resources/               Allure and logging settings
```

## Documentation

- [docs/TEST_PLAN.md](docs/TEST_PLAN.md): scope, test cases and expected results
- [docs/RATIONALE.md](docs/RATIONALE.md): why the suite is built this way, and the exact faults used to check it
- [sample-report/allure-report.html](sample-report/allure-report.html): a sample Allure report from [pipeline run 51550428147](https://github.com/kephas-here/frontline-tickets-api-tests/actions/runs/51550428147) at commit `1cd3c3f`, with all 42 tests passing. Download it and open it in a browser, because GitHub shows only its source

## Limits

- The API has no login, so none is tested.
- The API keeps its data in memory, so nothing is tested across a restart.
- The simultaneous tests can show that a race exists, but cannot prove that none does.
- There is no load testing.

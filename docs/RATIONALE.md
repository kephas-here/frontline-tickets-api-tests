# Rationale

Why the test suite is built the way it is. The test cases are in [TEST_PLAN.md](TEST_PLAN.md), and the run steps are in the [README](../README.md).

## Why the API is not in this repository

The API already has its own repository, so copying it here would mean keeping the same code in two places. The copy would fall behind, and the tests could pass against an old version while the real API was broken.

Instead, the pipeline downloads the API's `main` branch on every run, builds it, starts it and sends it HTTP requests. This has three benefits:

- **One source of truth.** The tests always run against the API's current code.
- **The API stays untouched.** The lab does not allow changes to its source, and nothing here can change it.
- **The tests see what the website sees.** They check responses, not internal classes, so the API can be rewritten without rewriting the tests.

The cost is that a change to the API does not start this pipeline. A nightly run covers that gap, so a fault could go unnoticed for up to a day. The next step would be a small workflow in the API repository that starts this one on each push.

## Why these five endpoints

The three claim endpoints are the ones I added in the last lab, and my supervisor asked for tests on the endpoints we added. They also hold the founder's biggest risks: double issuing and overselling.

Claims have no PUT or DELETE, and the brief asks for both methods. I chose the ticket type PUT and DELETE because they affect claims directly. Raising the capacity must let exactly one more buyer in (TC-TT-02), and a removed ticket type must not be claimable (TC-CL-16).

## How retry safety is proved

Checking that a retry returns 200 with the same claim id is not enough. The API could return the old claim and still use up a second ticket.

TC-CL-02 therefore puts two tickets on sale, claims one and retries it. A second buyer must still get a ticket, and a third must be refused. If the retry had used a ticket, the second buyer would be refused and the test would fail.

## How overselling is proved

TC-CL-03 sells the only ticket and checks that the next buyer gets a 409. That covers buyers who come one after another.

Buyers who arrive together are harder. TC-CL-05 sends 20 requests at once for one ticket. My first version did this once, and it still passed when I removed the lock from a copy of the API. About 1 round in 6 exposed the fault, so the test now runs 30 rounds, which should leave less than a 1% chance of missing it. It then failed in 5 runs out of 5 without the lock.

## Checking the tests with broken copies of the API

A test that never fails proves nothing. I made each change below in a separate copy of the API at commit `277808d` and ran the suite against it. The API repository was not changed.

| Fault | File | Original code | Changed to | Result |
| --- | --- | --- | --- | --- |
| Every retry is a new purchase | `ClaimController` | `idempotencyKey, request)` | `idempotencyKey + System.nanoTime(), request)` | 9 of 42 tests failed |
| No sold-out check | `ClaimService.hasCapacityRemaining` | `claims.countIssued(...) < ticketType.getCapacity()` | `true` | 5 of 42 tests failed |
| No lock | `ClaimService`, both uses | `synchronized (lockFor(ticketTypeId))` | `synchronized (new Object())` | TC-CL-05 failed in 5 runs out of 5 |

## How responses are checked

The brief warns that ticket tiers may add new fields. Comparing the whole payload would then break tests that have nothing to do with tiers. Each contract field is checked by name instead, and extra fields are ignored.

I did not rely on checking responses against the OpenAPI schema. The schema marks no response field as required, so an empty `{}` would pass.

Where the spec and the API disagree, such as a delete documented as 200 that returns 204, the tests follow the API because its behaviour is reasonable. The differences are listed in the test plan as documentation defects.

## Why the pipeline is built this way

- **Two containers.** The API and the tests run separately, and the tests wait until the API accepts connections.
- **The report comes before the failure.** Maven Failsafe runs the tests, Allure writes the report, and only then does the build fail. A report that exists only when everything passes would be missing exactly when it is needed.
- **A link as well as an artifact.** The artifact keeps each run's results for the team. GitHub Pages gives the founder one link to the latest report, with nothing to download.

## Tools

| Tool | Why |
| --- | --- |
| REST Assured 6.0.1 | The version the API project already uses, so the team maintains one. Version 7 moves its JSON support into separate modules |
| JUnit 6 | The version Allure's JUnit library is built for |
| Allure | Shows each request and response beside the test result, so a failure can be read without the console log |

## What the suite does not prove

- The API keeps its data in memory and locks inside one running copy. Two copies side by side could still oversell, and these tests would not show it.
- A test of simultaneous requests can show that a fault exists, but passing does not prove there is none.

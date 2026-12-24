# API test plan: Frontline Tickets

## Purpose

Prove, on every push, that the Frontline Tickets API never issues two tickets for one purchase, never sells more tickets than a ticket type holds, and keeps the endpoints in scope working as described.

The API under test is [kephas-here/frontline-tickets](https://github.com/kephas-here/frontline-tickets). Its code is not changed or copied here. This plan was written against commit `277808d`.

## The two guarantees that matter most

| Guarantee | Proved by | How it is proved |
| --- | --- | --- |
| A retried claim never issues a second ticket | **TC-CL-02** `ClaimRetryTest.retryDoesNotUseASecondTicket` | With 2 tickets on sale, claim with key A, then retry with key A. The retry returns 200 and the same claim id. A new key B still gets a ticket, and key C is refused. If the retry had used a ticket, key B would be refused |
| A sold-out ticket type is refused | **TC-CL-03** `ClaimSoldOutTest.soldOutTicketTypeIsRefused` | With 1 ticket on sale, the first claim gets 201. The second, with a new key, gets 409 and the message `Ticket type {id} is sold out` |

TC-CL-04 and TC-CL-05 repeat both checks with 20 requests sent at the same moment, because a double sale is most likely when requests overlap.

## Scope

The three claim endpoints added in the Spring Web Fundamentals lab, and two existing ticket type endpoints:

| Method | Path | What it does |
| --- | --- | --- |
| POST | `/api/events/{eventId}/ticket-types/{ticketTypeId}/claims` | Claim one ticket |
| GET | `/api/events/{eventId}/ticket-types/{ticketTypeId}/claims/{claimId}` | Fetch one claim |
| POST | `/api/events/{eventId}/ticket-types/{ticketTypeId}/claims/{claimId}/cancel` | Cancel a claim and give the ticket back |
| PUT | `/api/events/{eventId}/ticket-types/{id}` | Change a ticket type |
| DELETE | `/api/events/{eventId}/ticket-types/{id}` | Remove a ticket type |

Claims have no PUT or DELETE, and TC-CL-22 checks that both are refused. Changing and removing a ticket type are included because they decide whether a claim can succeed: capacity sets when tickets sell out, and a removed ticket type cannot be claimed.

The other event and ticket type endpoints existed before the claim work and have no test cases of their own. The suite calls them only to set up data and to confirm a change.

Capacity belongs to a ticket type, not to an event. In this plan, a "sold-out event" means an event whose ticket type has no tickets left.

**Not covered:** the event endpoints, listing, reading and adding ticket types, load testing, behaviour after a restart (the API keeps its data in memory), more than one running copy of the API, and login (the API has none).

## Tools

| Tool | Used for |
| --- | --- |
| Postman | Exploring the endpoints and checking them by hand, with the collection in [postman/](../postman) |
| REST Assured with JUnit, built by Maven | The automated suite |
| Docker and GitHub Actions | Running the suite on every push |
| Allure | The report for each run, including the actual result and pass or fail for each case |

## Test data and setup

1. Start the API with `mvn spring-boot:run` in its own repository. It listens on `http://localhost:8080`.
2. Each test creates its own event and ticket type, with the capacity it needs. No test relies on the sample events the API starts with, so tests can run in any order.
3. Each new purchase uses a new random `Idempotency-Key`. A key is reused only to test a retry or a clash.
4. For an unknown event or ticket type, create one, delete it, and use its id. The API never reuses ids. For an unknown claim, use the id `999999999`, because claims cannot be deleted.

Unless a row says otherwise, requests send `Content-Type: application/json` and use this data:

| Name in the tables | Body |
| --- | --- |
| valid event | `{"name":"QA Night","venue":"Accra Arena","startsAt":"2027-05-01T18:00:00"}` |
| valid ticket type | `{"name":"Standard","price":25.50,"capacity":10}` |
| valid buyer | `{"buyerName":"Ama Mensah","buyerEmail":"ama@example.com"}` |

## What the tests check

- **Status code**, exactly.
- **Headers:** `Content-Type` is JSON when there is a body. TC-CL-01 checks that `Location` points at the new claim and that a GET on it returns the same claim.
- **Body:** every field the contract names, by value where the value is known and by format where it is generated (ids and times).
- **New fields are allowed.** Tiered tickets may add fields, so no test compares the whole raw payload.
- **Simultaneous requests:** TC-CL-04 and TC-CL-05 check the status codes, and TC-CL-04 also checks that every response has the same claim id.
- **Error body:** every 400, 404 and 409 has `timestamp`, `status`, `error`, `message` and `fields`. `fields` names each invalid field on a validation error and is empty otherwise.

The response schemas in the OpenAPI spec mark no field as required, so an empty `{}` would pass a schema check. That is why the tests check each field directly.

Three cases run once per variation, so the 34 cases below run as 42 tests: TC-CL-13 (6 variations), TC-CL-22 (PUT and DELETE) and TC-CA-04 (3 variations).

## Test cases: claims

| ID | Endpoint | Scenario | Type | Precondition | Request data | Expected result |
| --- | --- | --- | --- | --- | --- | --- |
| TC-CL-01 | POST `.../claims` | Claim a ticket | Positive | Tickets available | valid buyer, new key | 201, `Location`, outcome `ISSUED`, `cancelledAt` null |
| TC-CL-02 | POST `.../claims` | **Retry does not use a second ticket** | Edge | Capacity 2 | Keys A, A, B, C | 201, then 200 with the same claim, then 201, then 409 |
| TC-CL-03 | POST `.../claims` | **Sold out** | Negative | Capacity 1, one claim issued | valid buyer, new key | 409 `Ticket type {id} is sold out` |
| TC-CL-04 | POST `.../claims` | 20 retries at once | Edge | Capacity 20 | The same key 20 times | One 201 and nineteen 200, all with the same claim id |
| TC-CL-05 | POST `.../claims` | 20 buyers, one ticket | Edge | Capacity 1 | 20 different keys, repeated 30 times on a new ticket type each time | One 201 and nineteen 409 every time |
| TC-CL-06 | POST `.../claims` | Retry after selling out | Edge | Capacity 1, claimed with key A | Key A again | 200 with the original claim |
| TC-CL-07 | POST `.../claims` | Retry with the email in capitals | Edge | Claimed with key A | Key A, `AMA@example.com` | 200 with the original claim |
| TC-CL-08 | POST `.../claims` | Key reused by another buyer | Negative | Claimed with key A | Key A, different buyer | 409 `This Idempotency-Key was already used with a different request` |
| TC-CL-09 | POST `.../claims` | Key reused on another ticket type | Negative | Claimed with key A | Key A, second ticket type | 409, same message as TC-CL-08 |
| TC-CL-10 | POST `.../claims` | Key missing | Negative | Tickets available | No `Idempotency-Key` | 400 `Missing required header: Idempotency-Key` |
| TC-CL-11 | POST `.../claims` | Key blank | Negative | Tickets available | Empty `Idempotency-Key` | 400 `Idempotency-Key must not be blank` |
| TC-CL-12 | POST `.../claims` | Key length limit | Edge | Tickets available | Keys of 255 and 256 characters | 201, then 400 `Idempotency-Key must be at most 255 characters` |
| TC-CL-13 | POST `.../claims` | Invalid buyer, 6 variations | Negative | Tickets available | Blank name; null name; blank email; null email; email `nope`; blank name with email `nope` | 400 each time, and `fields` names exactly the invalid fields |
| TC-CL-14 | POST `.../claims` | Name length limit | Edge | Tickets available | Names of 100 and 101 characters | 201, then 400 with `fields` naming `buyerName` |
| TC-CL-15 | POST `.../claims` | Unknown event | Negative | Event was deleted | valid buyer, new key | 404 `Event {id} not found` |
| TC-CL-16 | POST `.../claims` | Unknown ticket type | Negative | Ticket type was deleted | valid buyer, new key | 404 `Ticket type {id} not found for event {eventId}` |
| TC-CL-17 | GET `.../claims/{claimId}` | Read a claim | Positive | Claim issued | None | 200, all fields match the claim |
| TC-CL-18 | GET `.../claims/{claimId}` | Unknown claim | Negative | No claim has this id | Id `999999999` | 404 `Claim 999999999 not found` |
| TC-CL-19 | GET `.../claims/{claimId}` | Claim of another ticket type | Negative | Claim on the first of two ticket types | Second ticket type in the path | 404 `Claim {id} not found` |
| TC-CL-20 | GET `.../claims/abc` | Id is not a number | Negative | Ticket type exists | None | 400 `Invalid value for 'claimId'` |
| TC-CL-21 | POST `.../claims` | Broken JSON | Negative | Tickets available | `{bad`, new key | 400 `Request body is missing or not valid JSON` |
| TC-CL-22 | PUT, DELETE `.../claims/{claimId}` | Method not offered | Negative | Claim issued | valid buyer for PUT | 405 with `Allow: GET`, and the claim is unchanged |

## Test cases: cancelling a claim

| ID | Endpoint | Scenario | Type | Precondition | Request data | Expected result |
| --- | --- | --- | --- | --- | --- | --- |
| TC-CA-01 | POST `.../cancel` | Cancel gives the ticket back | Positive | Capacity 1, claim issued | Buyer's email | 200, outcome `CANCELLED`, `cancelledAt` set, and a new claim gets 201 |
| TC-CA-02 | POST `.../cancel` | Cancel twice | Edge | Claim cancelled | Buyer's email | 200 with the same `cancelledAt` |
| TC-CA-03 | POST `.../cancel` | Another person's email | Negative | Claim issued | `kofi@example.com` | 404 `Claim {id} not found`, and the claim is still `ISSUED` |
| TC-CA-04 | POST `.../cancel` | Invalid email, 3 variations | Negative | Claim issued | Null; blank; `nope` | 400 each time, `fields` names `buyerEmail` |
| TC-CA-05 | POST `.../cancel` | Unknown claim | Negative | No claim has this id | Id `999999999`, valid email | 404 `Claim 999999999 not found` |
| TC-CA-06 | POST `.../claims` | Retry with a cancelled claim's key | Negative | Claimed with key A, then cancelled | Key A again | 409 `Claim {id} was cancelled, use a new Idempotency-Key to claim again` |

Cancelling a sold-out refusal should give 409, but it is not in the list. The refusal response does not include the claim's id, so a client has no reliable way to find the record to cancel.

## Test cases: changing and removing a ticket type

| ID | Endpoint | Scenario | Type | Precondition | Request data | Expected result |
| --- | --- | --- | --- | --- | --- | --- |
| TC-TT-01 | PUT `.../ticket-types/{id}` | Change a ticket type | Positive | Ticket type exists | `{"name":"VIP","price":40.00,"capacity":2}` | 200 with the new values, and a later GET returns them |
| TC-TT-02 | PUT `.../ticket-types/{id}` | Raise the capacity after selling out | Edge | Capacity 1, one claim issued, next claim refused | Capacity 2 | 200, then one new claim gets 201 and the next gets 409 |
| TC-TT-03 | PUT `.../ticket-types/{id}` | Values below the limits | Negative | Ticket type exists | Blank name, price -1, capacity 0 | 400, `fields` names all three, and the ticket type is unchanged |
| TC-TT-04 | PUT `.../ticket-types/{id}` | Unknown ticket type | Negative | Ticket type was deleted | valid ticket type | 404 `Ticket type {id} not found for event {eventId}` |
| TC-TT-05 | DELETE `.../ticket-types/{id}` | Remove a ticket type | Positive | Ticket type exists | None | 204 with no body, and a later GET returns 404 |
| TC-TT-06 | DELETE `.../ticket-types/{id}` | Unknown ticket type | Negative | Ticket type was deleted | None | 404 `Ticket type {id} not found for event {eventId}` |

## Where the OpenAPI spec and the API disagree

Found by calling the running API at commit `277808d`. The spec served by the API is the same as its saved copy.

| Spec says | API does | What the tests expect |
| --- | --- | --- |
| `cancelledAt` is always a string | It is null until the claim is cancelled | null, then a date and time |
| Removing a ticket type returns 200 | It returns 204 with no body | 204 |
| Changing or removing a ticket type has no error responses | Both return 404 for an unknown ticket type, and a change with invalid values returns 400, all with the `ApiError` body | 400 and 404 with that body |

In each case the API's behaviour is reasonable and the spec is incomplete, so the tests follow the behaviour. These are reported as documentation defects for the API team, not fixed here.

## Pass and fail

The run fails if any test fails, and a failing test is never skipped or loosened to get a pass. If a test shows a real fault in the API, it is recorded as a defect.

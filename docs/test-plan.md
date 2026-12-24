# API test plan: Frontline Tickets

## Purpose

Prove, on every push, that the Frontline Tickets API never issues two tickets for one purchase, never sells more tickets than a ticket type holds, and keeps its existing endpoints working as described.

The API under test is [kephas-here/frontline-tickets](https://github.com/kephas-here/frontline-tickets). Its code is not changed or copied here. This plan was written against commit `277808d`.

## The two guarantees that matter most

| Guarantee | Proved by | How it is proved |
| --- | --- | --- |
| A retried claim never issues a second ticket | **TC-CL-02** `ClaimRetryTest.retryDoesNotUseASecondTicket` | With 2 tickets on sale, claim with key A, then retry with key A. The retry returns 200 and the same claim id. A new key B still gets a ticket, and key C is refused. If the retry had used a ticket, key B would be refused |
| A sold-out ticket type is refused | **TC-CL-03** `ClaimSoldOutTest.soldOutTicketTypeIsRefused` | With 1 ticket on sale, the first claim gets 201. The second, with a new key, gets 409 and the message `Ticket type {id} is sold out` |

TC-CL-04 and TC-CL-05 repeat both checks with 20 requests sent at the same moment, because a double sale is most likely when requests overlap.

## Scope

| Resource | Path | Methods |
| --- | --- | --- |
| Events | `/api/events`, `/api/events/{id}` | GET, POST, PUT, DELETE |
| Ticket types | `/api/events/{eventId}/ticket-types`, `.../{id}` | GET, POST, PUT, DELETE |
| Claims | `/api/events/{eventId}/ticket-types/{ticketTypeId}/claims`, `.../{claimId}` | POST, GET |
| Cancel a claim | `.../claims/{claimId}/cancel` | POST |

Claims have no PUT or DELETE. TC-CL-22 checks that both are refused.

Capacity belongs to a ticket type, not to an event. In this plan, a "sold-out event" means an event whose ticket type has no tickets left.

**Not covered:** load testing, behaviour after a restart (the API keeps its data in memory), more than one running copy of the API, and login (the API has none).

## Tools

| Tool | Used for |
| --- | --- |
| Postman | Exploring the endpoints and checking them by hand |
| REST Assured with JUnit, built by Maven | The automated suite |
| Docker and GitHub Actions | Running the suite on every push |
| Allure | The report for each run, including the actual result and pass or fail for each case |

## Test data and setup

1. Start the API with `mvn spring-boot:run` in its own repository. It listens on `http://localhost:8080`.
2. Each test creates its own event and ticket type, with the capacity it needs. No test relies on the sample events the API starts with, so tests can run in any order.
3. Each new purchase uses a new random `Idempotency-Key`. A key is reused only to test a retry or a clash.
4. For an "unknown" id, create a record, delete it, and use its id. The API never reuses ids.

Unless a row says otherwise, requests send `Content-Type: application/json` and use this data:

| Name in the tables | Body |
| --- | --- |
| valid event | `{"name":"QA Night","venue":"Accra Arena","startsAt":"2027-05-01T18:00:00"}` |
| valid ticket type | `{"name":"Standard","price":25.50,"capacity":10}` |
| valid buyer | `{"buyerName":"Ama Mensah","buyerEmail":"ama@example.com"}` |

## What every test checks

- **Status code**, exactly.
- **Headers:** `Content-Type` is JSON when there is a body. `Location` on every 201 points at the new record, and a GET on it returns that record.
- **Body:** every field the contract names, by value where the value is known and by format where it is generated (ids and times).
- **New fields are allowed.** Tiered tickets may add fields, so no test compares the whole raw payload.
- **Error body:** every 400, 404 and 409 has `timestamp`, `status`, `error`, `message` and `fields`. `fields` names each invalid field on a validation error and is empty otherwise.

The response schemas in the OpenAPI spec mark no field as required, so an empty `{}` would pass a schema check. That is why the tests check each field directly.

## Test cases: events

| ID | Endpoint | Scenario | Type | Precondition | Request data | Expected result |
| --- | --- | --- | --- | --- | --- | --- |
| TC-EV-01 | POST `/api/events` | Add an event | Positive | None | valid event | 201, `Location`, body matches the request and has an id |
| TC-EV-02 | GET `/api/events` | List events | Positive | Event exists | None | 200, the list contains the event |
| TC-EV-03 | GET `/api/events/{id}` | Read an event | Positive | Event exists | None | 200, all fields match |
| TC-EV-04 | PUT `/api/events/{id}` | Change an event | Positive | Event exists | New name, venue and time | 200 with the new values, and a later GET returns them |
| TC-EV-05 | DELETE `/api/events/{id}` | Remove an event | Positive | Event exists | None | 204 with no body, and a later GET returns 404 |
| TC-EV-06 | POST `/api/events` | Required values missing | Negative | None | Blank name and venue, no `startsAt` | 400, `fields` names all three |
| TC-EV-07 | POST `/api/events` | Broken JSON | Negative | None | `{bad` | 400 `Request body is missing or not valid JSON` |
| TC-EV-08 | GET, PUT, DELETE `/api/events/{id}` | Unknown event | Negative | Event was deleted | valid event for PUT | 404 `Event {id} not found` for each method |
| TC-EV-09 | GET `/api/events/abc` | Id is not a number | Negative | None | None | 400 `Invalid value for 'id'` |
| TC-EV-10 | PUT `/api/events/{id}` | Invalid change | Negative | Event exists | Blank name | 400, `fields` names `name`, and the event is unchanged |

## Test cases: ticket types

| ID | Endpoint | Scenario | Type | Precondition | Request data | Expected result |
| --- | --- | --- | --- | --- | --- | --- |
| TC-TT-01 | POST `.../ticket-types` | Add a ticket type | Positive | Event exists | valid ticket type | 201, `Location`, body matches and has the event's id |
| TC-TT-02 | GET `.../ticket-types` | List ticket types | Positive | Event has two | None | 200, exactly those two |
| TC-TT-03 | GET `.../ticket-types/{id}` | Read a ticket type | Positive | Ticket type exists | None | 200, all fields match |
| TC-TT-04 | PUT `.../ticket-types/{id}` | Change a ticket type | Positive | Ticket type exists | New name, price and capacity | 200 with the new values, and a later GET returns them |
| TC-TT-05 | DELETE `.../ticket-types/{id}` | Remove a ticket type | Positive | Ticket type exists | None | 204 with no body, and a later GET returns 404 |
| TC-TT-06 | POST `.../ticket-types` | Lowest allowed values | Edge | Event exists | price 0, capacity 1 | 201 |
| TC-TT-07 | POST `.../ticket-types` | Values below the limits | Negative | Event exists | Blank name, price -1, capacity 0 | 400, `fields` names all three |
| TC-TT-08 | GET, POST `.../ticket-types` | Unknown event | Negative | Event was deleted | valid ticket type for POST | 404 `Event {id} not found` |
| TC-TT-09 | GET, PUT, DELETE `.../ticket-types/{id}` | Unknown ticket type | Negative | Ticket type was deleted | valid ticket type for PUT | 404 `Ticket type {id} not found for event {eventId}` |
| TC-TT-10 | GET `.../ticket-types/{id}` | Ticket type of another event | Negative | Two events, ticket type on the first | Second event's id in the path | 404 `Ticket type {id} not found for event {eventId}` |
| TC-TT-11 | PUT `.../ticket-types/{id}` | Invalid change | Negative | Ticket type exists | capacity 0 | 400, `fields` names `capacity`, and the ticket type is unchanged |

## Test cases: claims

| ID | Endpoint | Scenario | Type | Precondition | Request data | Expected result |
| --- | --- | --- | --- | --- | --- | --- |
| TC-CL-01 | POST `.../claims` | Claim a ticket | Positive | Tickets available | valid buyer, new key | 201, `Location`, outcome `ISSUED`, `cancelledAt` null |
| TC-CL-02 | POST `.../claims` | **Retry does not use a second ticket** | Edge | Capacity 2 | Keys A, A, B, C | 201, then 200 with the same claim, then 201, then 409 |
| TC-CL-03 | POST `.../claims` | **Sold out** | Negative | Capacity 1, one claim issued | valid buyer, new key | 409 `Ticket type {id} is sold out` |
| TC-CL-04 | POST `.../claims` | 20 retries at once | Edge | Capacity 20 | The same key 20 times | One 201 and nineteen 200, all with the same claim id |
| TC-CL-05 | POST `.../claims` | 20 buyers, one ticket | Edge | Capacity 1 | 20 different keys | One 201 and nineteen 409 |
| TC-CL-06 | POST `.../claims` | Retry after selling out | Edge | Capacity 1, claimed with key A | Key A again | 200 with the original claim |
| TC-CL-07 | POST `.../claims` | Retry with the email in capitals | Edge | Claimed with key A | Key A, `AMA@example.com` | 200 with the original claim |
| TC-CL-08 | POST `.../claims` | Key reused by another buyer | Negative | Claimed with key A | Key A, different buyer | 409 `This Idempotency-Key was already used with a different request` |
| TC-CL-09 | POST `.../claims` | Key reused on another ticket type | Negative | Claimed with key A | Key A, second ticket type | 409, same message as TC-CL-08 |
| TC-CL-10 | POST `.../claims` | Key missing | Negative | Tickets available | No `Idempotency-Key` | 400 `Missing required header: Idempotency-Key` |
| TC-CL-11 | POST `.../claims` | Key blank | Negative | Tickets available | Empty `Idempotency-Key` | 400 `Idempotency-Key must not be blank` |
| TC-CL-12 | POST `.../claims` | Key length limit | Edge | Tickets available | Keys of 255 and 256 characters | 201, then 400 `Idempotency-Key must be at most 255 characters` |
| TC-CL-13 | POST `.../claims` | Invalid buyer | Negative | Tickets available | Blank name, email `nope` | 400, `fields` names both |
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
| TC-CA-04 | POST `.../cancel` | Invalid email | Negative | Claim issued | `nope` | 400, `fields` names `buyerEmail` |
| TC-CA-05 | POST `.../cancel` | Unknown claim | Negative | No claim has this id | Id `999999999`, valid email | 404 `Claim 999999999 not found` |
| TC-CA-06 | POST `.../claims` | Retry with a cancelled claim's key | Negative | Claimed with key A, then cancelled | Key A again | 409 `Claim {id} was cancelled, use a new Idempotency-Key to claim again` |

Cancelling a sold-out refusal should give 409, but it is not in the list. The refusal response does not include the claim's id, so a client has no reliable way to find the record to cancel.

## Where the OpenAPI spec and the API disagree

Found by calling the running API at commit `277808d`. The spec served by the API is the same as its saved copy.

| Spec says | API does | What the tests expect |
| --- | --- | --- |
| Adding an event or ticket type returns 200 | Returns 201 with `Location` | 201 |
| Deleting an event or ticket type returns 200 | Returns 204 with no body | 204 |
| Event and ticket type endpoints list no error responses | They return 400 and 404 with the `ApiError` body | 400 and 404 with that body |
| `cancelledAt` is always a string | It is null until the claim is cancelled | null, then a date and time |
| `startsAt` is a `date-time`, which needs a time zone | It has none, for example `2027-05-01T18:00:00` | The value that was sent |

In each case the API's behaviour is reasonable and the spec is incomplete, so the tests follow the behaviour. These are reported as documentation defects for the API team, not fixed here.

## Pass and fail

The run fails if any test fails, and a failing test is never skipped or loosened to get a pass. If a test shows a real fault in the API, it is recorded as a defect.

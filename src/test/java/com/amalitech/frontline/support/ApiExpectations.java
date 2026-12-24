package com.amalitech.frontline.support;

import static org.hamcrest.Matchers.anEmptyMap;
import static org.hamcrest.Matchers.blankOrNullString;
import static org.hamcrest.Matchers.comparesEqualTo;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasToString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

import io.restassured.builder.ResponseSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.specification.ResponseSpecification;
import org.hamcrest.Matcher;

/**
 * The response shapes the contract promises. Each field is checked by name, so a field added
 * later does not fail a test.
 */
public final class ApiExpectations {

  // Example: 2026-12-24T07:58:38.429794300Z
  private static final String UTC_TIMESTAMP =
      "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z";

  private ApiExpectations() {}

  public static ResponseSpecification issuedClaim(TicketType ticketType, Buyer buyer) {
    return claim(ticketType, buyer)
        .expectBody("outcome", equalTo("ISSUED"))
        .expectBody("cancelledAt", nullValue())
        .build();
  }

  public static ResponseSpecification cancelledClaim(TicketType ticketType, Buyer buyer) {
    return claim(ticketType, buyer)
        .expectBody("outcome", equalTo("CANCELLED"))
        .expectBody("cancelledAt", matchesPattern(UTC_TIMESTAMP))
        .build();
  }

  public static ResponseSpecification ticketType(TicketType identity, TicketTypeRequest details) {
    return json()
        .expectBody("id", sameId(identity.id()))
        .expectBody("eventId", sameId(identity.eventId()))
        .expectBody("name", equalTo(details.name()))
        .expectBody("price", comparesEqualTo(details.price()))
        .expectBody("capacity", equalTo(details.capacity()))
        .build();
  }

  public static ResponseSpecification badRequest(String message) {
    return error(400, "Bad Request", message).expectBody("fields", anEmptyMap()).build();
  }

  public static ResponseSpecification invalidFields(String... fieldNames) {
    return error(400, "Bad Request", "Invalid request")
        .expectBody("fields.keySet()", containsInAnyOrder(fieldNames))
        .expectBody("fields.values()", everyItem(not(blankOrNullString())))
        .build();
  }

  public static ResponseSpecification notFound(String message) {
    return error(404, "Not Found", message).expectBody("fields", anEmptyMap()).build();
  }

  public static ResponseSpecification ticketTypeNotFound(TicketType ticketType) {
    return notFound(
        "Ticket type " + ticketType.id() + " not found for event " + ticketType.eventId());
  }

  public static ResponseSpecification conflict(String message) {
    return error(409, "Conflict", message).expectBody("fields", anEmptyMap()).build();
  }

  public static ResponseSpecification soldOut(TicketType ticketType) {
    return conflict("Ticket type " + ticketType.id() + " is sold out");
  }

  private static ResponseSpecBuilder claim(TicketType ticketType, Buyer buyer) {
    return json()
        .expectBody("id", greaterThan(0))
        .expectBody("eventId", sameId(ticketType.eventId()))
        .expectBody("ticketTypeId", sameId(ticketType.id()))
        .expectBody("buyerName", equalTo(buyer.buyerName()))
        .expectBody("buyerEmail", equalTo(buyer.buyerEmail()))
        .expectBody("createdAt", matchesPattern(UTC_TIMESTAMP))
        .expectBody("$", hasKey("cancelledAt"));
  }

  private static ResponseSpecBuilder error(int status, String reason, String message) {
    return json()
        .expectStatusCode(status)
        .expectBody("timestamp", matchesPattern(UTC_TIMESTAMP))
        .expectBody("status", equalTo(status))
        .expectBody("error", equalTo(reason))
        .expectBody("message", equalTo(message));
  }

  private static ResponseSpecBuilder json() {
    return new ResponseSpecBuilder().expectContentType(ContentType.JSON);
  }

  // JSON ids are read as Integer or Long depending on size, so they are compared as text.
  private static Matcher<Object> sameId(long id) {
    return hasToString(Long.toString(id));
  }
}

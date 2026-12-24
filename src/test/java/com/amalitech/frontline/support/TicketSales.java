package com.amalitech.frontline.support;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/** Puts tickets on sale for one test, each under a new event, and removes the events afterwards. */
public final class TicketSales implements AfterEachCallback {

  private final List<Long> eventIds = new ArrayList<>();

  public TicketType open(int capacity) {
    return addTicketType(createEvent(), capacity);
  }

  public TicketType openForSameEvent(TicketType existing, int capacity) {
    return addTicketType(existing.eventId(), capacity);
  }

  public TicketType openThenRemove() {
    TicketType ticketType = open(1);
    given(ApiRequests.forTicketType(ticketType))
        .when()
        .delete(ApiPaths.TICKET_TYPE)
        .then()
        .statusCode(204);
    return ticketType;
  }

  public TicketType openThenRemoveEvent() {
    TicketType ticketType = open(1);
    deleteEvent(ticketType.eventId());
    eventIds.remove(ticketType.eventId());
    return ticketType;
  }

  /**
   * Tries every delete even if one fails, then reports all failures. JUnit attaches them to the
   * test's own failure, so they never hide it.
   */
  @Override
  public void afterEach(ExtensionContext context) {
    assertAll("Removing test events", eventIds.stream().map(id -> () -> deleteEvent(id)));
  }

  private long createEvent() {
    long eventId =
        given(ApiRequests.json())
            .body(EventRequest.QA_NIGHT)
            .when()
            .post(ApiPaths.EVENTS)
            .then()
            .statusCode(201)
            .extract()
            .jsonPath()
            .getLong("id");
    eventIds.add(eventId);
    return eventId;
  }

  private static TicketType addTicketType(long eventId, int capacity) {
    return given(ApiRequests.json())
        .pathParam("eventId", eventId)
        .body(TicketTypeRequest.standardWithCapacity(capacity))
        .when()
        .post(ApiPaths.TICKET_TYPES)
        .then()
        .statusCode(201)
        .extract()
        .as(TicketType.class);
  }

  private static void deleteEvent(long eventId) {
    given(ApiRequests.json())
        .pathParam("eventId", eventId)
        .when()
        .delete(ApiPaths.EVENT)
        .then()
        .statusCode(204);
  }
}

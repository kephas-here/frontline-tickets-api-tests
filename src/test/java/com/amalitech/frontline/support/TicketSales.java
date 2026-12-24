package com.amalitech.frontline.support;

import static io.restassured.RestAssured.given;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/** Puts tickets on sale for one test, each under a new event, and removes the events afterwards. */
public final class TicketSales implements AfterEachCallback {

  private static final Map<String, String> EVENT =
      Map.of("name", "QA Night", "venue", "Accra Arena", "startsAt", "2027-05-01T18:00:00");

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

  @Override
  public void afterEach(ExtensionContext context) {
    eventIds.forEach(TicketSales::deleteEvent);
    eventIds.clear();
  }

  private long createEvent() {
    long eventId =
        given(ApiRequests.json())
            .body(EVENT)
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

package com.amalitech.frontline.tickettypes;

import static com.amalitech.frontline.support.ApiExpectations.ticketTypeNotFound;
import static com.amalitech.frontline.support.ApiRequests.forTicketType;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.emptyString;

import com.amalitech.frontline.support.ApiPaths;
import com.amalitech.frontline.support.TicketSales;
import com.amalitech.frontline.support.TicketType;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

@Feature("Removing a ticket type")
class TicketTypeDeleteTest {

  @RegisterExtension final TicketSales ticketSales = new TicketSales();

  @Test
  @DisplayName("TC-TT-05: A ticket type can be removed")
  void ticketTypeCanBeRemoved() {
    TicketType standard = ticketSales.open(10);

    given(forTicketType(standard))
        .when()
        .delete(ApiPaths.TICKET_TYPE)
        .then()
        .statusCode(204)
        .body(emptyString());
    given(forTicketType(standard))
        .when()
        .get(ApiPaths.TICKET_TYPE)
        .then()
        .spec(ticketTypeNotFound(standard));
  }

  @Test
  @DisplayName("TC-TT-06: Removing an unknown ticket type is not found")
  void unknownTicketTypeIsNotFound() {
    TicketType removed = ticketSales.openThenRemove();

    given(forTicketType(removed))
        .when()
        .delete(ApiPaths.TICKET_TYPE)
        .then()
        .spec(ticketTypeNotFound(removed));
  }
}

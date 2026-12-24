package com.amalitech.frontline.tickettypes;

import static com.amalitech.frontline.support.ApiExpectations.invalidFields;
import static com.amalitech.frontline.support.ApiExpectations.soldOut;
import static com.amalitech.frontline.support.ApiExpectations.ticketType;
import static com.amalitech.frontline.support.ApiExpectations.ticketTypeNotFound;
import static com.amalitech.frontline.support.ApiRequests.forTicketType;
import static com.amalitech.frontline.support.ApiRequests.newKey;
import static com.amalitech.frontline.support.ApiRequests.purchase;
import static com.amalitech.frontline.support.TicketTypeRequest.standardWithCapacity;
import static io.restassured.RestAssured.given;

import com.amalitech.frontline.support.ApiPaths;
import com.amalitech.frontline.support.Buyer;
import com.amalitech.frontline.support.Purchases;
import com.amalitech.frontline.support.TicketSales;
import com.amalitech.frontline.support.TicketType;
import com.amalitech.frontline.support.TicketTypeRequest;
import io.qameta.allure.Feature;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

@Feature("Changing a ticket type")
class TicketTypeUpdateTest {

  @RegisterExtension final TicketSales ticketSales = new TicketSales();

  @Test
  @DisplayName("TC-TT-01: A ticket type can be changed")
  void ticketTypeCanBeChanged() {
    TicketType standard = ticketSales.open(10);
    TicketTypeRequest vip = new TicketTypeRequest("VIP", new BigDecimal("40.00"), 2);

    given(forTicketType(standard))
        .body(vip)
        .when()
        .put(ApiPaths.TICKET_TYPE)
        .then()
        .statusCode(200)
        .spec(ticketType(standard, vip));
    assertStoredAs(standard, vip);
  }

  @Test
  @DisplayName("TC-TT-02: Raising the capacity by one lets one more buyer in")
  void raisingCapacityLetsOneMoreBuyerIn() {
    TicketType standard = ticketSales.open(1);
    Purchases.issue(standard);
    assertSoldOut(standard);

    given(forTicketType(standard))
        .body(standardWithCapacity(2))
        .when()
        .put(ApiPaths.TICKET_TYPE)
        .then()
        .statusCode(200)
        .spec(ticketType(standard, standardWithCapacity(2)));

    Purchases.issue(standard, newKey(), Buyer.KOFI);
    assertSoldOut(standard);
  }

  @Test
  @DisplayName("TC-TT-03: Values below the limits are refused and change nothing")
  void valuesBelowLimitsAreRefused() {
    TicketType standard = ticketSales.open(10);

    given(forTicketType(standard))
        .body(new TicketTypeRequest(" ", new BigDecimal("-1"), 0))
        .when()
        .put(ApiPaths.TICKET_TYPE)
        .then()
        .spec(invalidFields("name", "price", "capacity"));
    assertStoredAs(standard, standardWithCapacity(10));
  }

  @Test
  @DisplayName("TC-TT-04: Changing an unknown ticket type is not found")
  void unknownTicketTypeIsNotFound() {
    TicketType removed = ticketSales.openThenRemove();

    given(forTicketType(removed))
        .body(standardWithCapacity(10))
        .when()
        .put(ApiPaths.TICKET_TYPE)
        .then()
        .spec(ticketTypeNotFound(removed));
  }

  private static void assertStoredAs(TicketType identity, TicketTypeRequest details) {
    given(forTicketType(identity))
        .when()
        .get(ApiPaths.TICKET_TYPE)
        .then()
        .statusCode(200)
        .spec(ticketType(identity, details));
  }

  private static void assertSoldOut(TicketType ticketType) {
    given(purchase(ticketType, newKey()))
        .body(Buyer.KOFI)
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .spec(soldOut(ticketType));
  }
}

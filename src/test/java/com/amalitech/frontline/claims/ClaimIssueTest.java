package com.amalitech.frontline.claims;

import static com.amalitech.frontline.support.ApiExpectations.issuedClaim;
import static com.amalitech.frontline.support.ApiExpectations.notFound;
import static com.amalitech.frontline.support.ApiExpectations.ticketTypeNotFound;
import static com.amalitech.frontline.support.ApiRequests.json;
import static com.amalitech.frontline.support.ApiRequests.newKey;
import static com.amalitech.frontline.support.ApiRequests.purchase;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.endsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.amalitech.frontline.support.ApiPaths;
import com.amalitech.frontline.support.Buyer;
import com.amalitech.frontline.support.Claim;
import com.amalitech.frontline.support.TicketSales;
import com.amalitech.frontline.support.TicketType;
import io.qameta.allure.Feature;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

@Feature("Claiming a ticket")
class ClaimIssueTest {

  @RegisterExtension final TicketSales ticketSales = new TicketSales();

  @Test
  @DisplayName("TC-CL-01: A claim issues a ticket and says where to find it")
  void claimIssuesTicketWithLocation() {
    TicketType ticketType = ticketSales.open(10);

    Response response =
        given(purchase(ticketType, newKey())).body(Buyer.AMA).when().post(ApiPaths.CLAIMS);

    response.then().statusCode(201).spec(issuedClaim(ticketType, Buyer.AMA));
    Claim issued = response.as(Claim.class);
    String claimPath =
        "/api/events/%d/ticket-types/%d/claims/%d"
            .formatted(ticketType.eventId(), ticketType.id(), issued.id());
    response.then().header("Location", endsWith(claimPath));
    Claim found =
        given(json())
            .when()
            .get(response.header("Location"))
            .then()
            .statusCode(200)
            .extract()
            .as(Claim.class);
    assertEquals(issued, found);
  }

  @Test
  @DisplayName("TC-CL-15: A claim for an unknown event is refused")
  void claimForUnknownEventIsRefused() {
    TicketType removed = ticketSales.openThenRemoveEvent();

    given(purchase(removed, newKey()))
        .body(Buyer.AMA)
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .spec(notFound("Event " + removed.eventId() + " not found"));
  }

  @Test
  @DisplayName("TC-CL-16: A claim for an unknown ticket type is refused")
  void claimForUnknownTicketTypeIsRefused() {
    TicketType removed = ticketSales.openThenRemove();

    given(purchase(removed, newKey()))
        .body(Buyer.AMA)
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .spec(ticketTypeNotFound(removed));
  }
}

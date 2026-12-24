package com.amalitech.frontline.claims;

import static com.amalitech.frontline.support.ApiExpectations.soldOut;
import static com.amalitech.frontline.support.ApiRequests.newKey;
import static com.amalitech.frontline.support.ApiRequests.purchase;
import static io.restassured.RestAssured.given;

import com.amalitech.frontline.support.ApiPaths;
import com.amalitech.frontline.support.Buyer;
import com.amalitech.frontline.support.Purchases;
import com.amalitech.frontline.support.TicketSales;
import com.amalitech.frontline.support.TicketType;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

@Feature("Selling out")
class ClaimSoldOutTest {

  @RegisterExtension final TicketSales ticketSales = new TicketSales();

  @Test
  @DisplayName("TC-CL-03: A claim on a sold-out ticket type is refused")
  void soldOutTicketTypeIsRefused() {
    TicketType ticketType = ticketSales.open(1);
    Purchases.issue(ticketType, newKey(), Buyer.AMA);

    given(purchase(ticketType, newKey()))
        .body(Buyer.KOFI)
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .spec(soldOut(ticketType));
  }
}

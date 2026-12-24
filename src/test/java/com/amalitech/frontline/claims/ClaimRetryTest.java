package com.amalitech.frontline.claims;

import static com.amalitech.frontline.support.ApiExpectations.conflict;
import static com.amalitech.frontline.support.ApiExpectations.issuedClaim;
import static com.amalitech.frontline.support.ApiExpectations.soldOut;
import static com.amalitech.frontline.support.ApiRequests.newKey;
import static com.amalitech.frontline.support.ApiRequests.purchase;
import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.amalitech.frontline.support.ApiPaths;
import com.amalitech.frontline.support.Buyer;
import com.amalitech.frontline.support.Claim;
import com.amalitech.frontline.support.Purchases;
import com.amalitech.frontline.support.TicketSales;
import com.amalitech.frontline.support.TicketType;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

@Feature("Retrying a claim")
class ClaimRetryTest {

  private static final String KEY_REUSED =
      "This Idempotency-Key was already used with a different request";

  @RegisterExtension final TicketSales ticketSales = new TicketSales();

  @Test
  @DisplayName("TC-CL-02: A retried claim does not use a second ticket")
  void retryDoesNotUseASecondTicket() {
    TicketType ticketType = ticketSales.open(2);
    String retriedKey = newKey();
    Claim original = Purchases.issue(ticketType, retriedKey, Buyer.AMA);

    Claim retried = retry(ticketType, retriedKey, Buyer.AMA);

    assertEquals(original, retried);
    Purchases.issue(ticketType, newKey(), Buyer.KOFI);
    given(purchase(ticketType, newKey()))
        .body(Buyer.KOFI)
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .spec(soldOut(ticketType));
  }

  @Test
  @DisplayName("TC-CL-06: A retry after selling out returns the original claim")
  void retryAfterSellingOutReturnsOriginalClaim() {
    TicketType ticketType = ticketSales.open(1);
    String retriedKey = newKey();
    Claim original = Purchases.issue(ticketType, retriedKey, Buyer.AMA);
    given(purchase(ticketType, newKey()))
        .body(Buyer.KOFI)
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .spec(soldOut(ticketType));

    Claim retried = retry(ticketType, retriedKey, Buyer.AMA);

    assertEquals(original, retried);
  }

  @Test
  @DisplayName("TC-CL-07: A retry with the email in capitals returns the original claim")
  void retryWithEmailInCapitalsReturnsOriginalClaim() {
    TicketType ticketType = ticketSales.open(10);
    String retriedKey = newKey();
    Claim original = Purchases.issue(ticketType, retriedKey, Buyer.AMA);

    Claim retried =
        retry(ticketType, retriedKey, new Buyer(Buyer.AMA.buyerName(), "AMA@example.com"));

    assertEquals(original, retried);
  }

  @Test
  @DisplayName("TC-CL-08: A key reused by another buyer is refused")
  void keyReusedByAnotherBuyerIsRefused() {
    TicketType ticketType = ticketSales.open(10);
    String usedKey = newKey();
    Purchases.issue(ticketType, usedKey, Buyer.AMA);

    given(purchase(ticketType, usedKey))
        .body(Buyer.KOFI)
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .spec(conflict(KEY_REUSED));
  }

  @Test
  @DisplayName("TC-CL-09: A key reused on another ticket type is refused")
  void keyReusedOnAnotherTicketTypeIsRefused() {
    TicketType ticketType = ticketSales.open(10);
    TicketType otherTicketType = ticketSales.openForSameEvent(ticketType, 10);
    String usedKey = newKey();
    Purchases.issue(ticketType, usedKey, Buyer.AMA);

    given(purchase(otherTicketType, usedKey))
        .body(Buyer.AMA)
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .spec(conflict(KEY_REUSED));
  }

  private static Claim retry(TicketType ticketType, String usedKey, Buyer buyer) {
    return given(purchase(ticketType, usedKey))
        .body(buyer)
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .statusCode(200)
        .spec(issuedClaim(ticketType, buyer.asStored()))
        .extract()
        .as(Claim.class);
  }
}

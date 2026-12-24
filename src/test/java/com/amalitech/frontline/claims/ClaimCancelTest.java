package com.amalitech.frontline.claims;

import static com.amalitech.frontline.support.ApiExpectations.cancelledClaim;
import static com.amalitech.frontline.support.ApiExpectations.conflict;
import static com.amalitech.frontline.support.ApiExpectations.invalidFields;
import static com.amalitech.frontline.support.ApiExpectations.issuedClaim;
import static com.amalitech.frontline.support.ApiExpectations.notFound;
import static com.amalitech.frontline.support.ApiRequests.UNKNOWN_ID;
import static com.amalitech.frontline.support.ApiRequests.forClaim;
import static com.amalitech.frontline.support.ApiRequests.newKey;
import static com.amalitech.frontline.support.ApiRequests.purchase;
import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.amalitech.frontline.support.ApiPaths;
import com.amalitech.frontline.support.Buyer;
import com.amalitech.frontline.support.CancelRequest;
import com.amalitech.frontline.support.Claim;
import com.amalitech.frontline.support.Purchases;
import com.amalitech.frontline.support.TicketSales;
import com.amalitech.frontline.support.TicketType;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

@Feature("Cancelling a claim")
class ClaimCancelTest {

  private static final CancelRequest BY_AMA = new CancelRequest(Buyer.AMA.buyerEmail());

  @RegisterExtension final TicketSales ticketSales = new TicketSales();

  @Test
  @DisplayName("TC-CA-01: Cancelling gives the ticket back")
  void cancellingGivesTheTicketBack() {
    TicketType ticketType = ticketSales.open(1);
    Claim issued = Purchases.issue(ticketType);

    given(forClaim(ticketType, issued.id()))
        .body(BY_AMA)
        .when()
        .post(ApiPaths.CANCEL_CLAIM)
        .then()
        .statusCode(200)
        .spec(cancelledClaim(ticketType, Buyer.AMA));
    given(purchase(ticketType, newKey()))
        .body(Buyer.KOFI)
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .statusCode(201)
        .spec(issuedClaim(ticketType, Buyer.KOFI));
  }

  @Test
  @DisplayName("TC-CA-02: Cancelling twice changes nothing")
  void cancellingTwiceChangesNothing() {
    TicketType ticketType = ticketSales.open(10);
    Claim cancelled = Purchases.issueThenCancel(ticketType, newKey());

    Claim cancelledAgain =
        given(forClaim(ticketType, cancelled.id()))
            .body(BY_AMA)
            .when()
            .post(ApiPaths.CANCEL_CLAIM)
            .then()
            .statusCode(200)
            .spec(cancelledClaim(ticketType, Buyer.AMA))
            .extract()
            .as(Claim.class);

    assertEquals(cancelled, cancelledAgain);
  }

  @Test
  @DisplayName("TC-CA-03: Another person cannot cancel a claim")
  void anotherPersonCannotCancel() {
    TicketType ticketType = ticketSales.open(10);
    Claim issued = Purchases.issue(ticketType);

    given(forClaim(ticketType, issued.id()))
        .body(new CancelRequest(Buyer.KOFI.buyerEmail()))
        .when()
        .post(ApiPaths.CANCEL_CLAIM)
        .then()
        .spec(notFound("Claim " + issued.id() + " not found"));
    given(forClaim(ticketType, issued.id()))
        .when()
        .get(ApiPaths.CLAIM)
        .then()
        .statusCode(200)
        .spec(issuedClaim(ticketType, Buyer.AMA));
  }

  @ParameterizedTest(name = "(email {0})")
  @DisplayName("TC-CA-04: Cancelling with an invalid email is refused")
  @NullAndEmptySource
  @ValueSource(strings = "nope")
  void invalidEmailIsRefused(String invalidEmail) {
    TicketType ticketType = ticketSales.open(10);
    Claim issued = Purchases.issue(ticketType);

    given(forClaim(ticketType, issued.id()))
        .body(new CancelRequest(invalidEmail))
        .when()
        .post(ApiPaths.CANCEL_CLAIM)
        .then()
        .spec(invalidFields("buyerEmail"));
  }

  @Test
  @DisplayName("TC-CA-05: Cancelling an unknown claim is not found")
  void unknownClaimIsNotFound() {
    TicketType ticketType = ticketSales.open(10);

    given(forClaim(ticketType, UNKNOWN_ID))
        .body(BY_AMA)
        .when()
        .post(ApiPaths.CANCEL_CLAIM)
        .then()
        .spec(notFound("Claim " + UNKNOWN_ID + " not found"));
  }

  @Test
  @DisplayName("TC-CA-06: The key of a cancelled claim cannot be used again")
  void keyOfCancelledClaimIsRefused() {
    TicketType ticketType = ticketSales.open(10);
    String usedKey = newKey();
    Claim cancelled = Purchases.issueThenCancel(ticketType, usedKey);

    String refusal =
        "Claim %d was cancelled, use a new Idempotency-Key to claim again"
            .formatted(cancelled.id());
    given(purchase(ticketType, usedKey))
        .body(Buyer.AMA)
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .spec(conflict(refusal));
  }
}

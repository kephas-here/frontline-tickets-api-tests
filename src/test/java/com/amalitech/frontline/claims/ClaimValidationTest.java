package com.amalitech.frontline.claims;

import static com.amalitech.frontline.support.ApiExpectations.badRequest;
import static com.amalitech.frontline.support.ApiExpectations.invalidFields;
import static com.amalitech.frontline.support.ApiExpectations.issuedClaim;
import static com.amalitech.frontline.support.ApiRequests.forTicketType;
import static com.amalitech.frontline.support.ApiRequests.newKey;
import static com.amalitech.frontline.support.ApiRequests.purchase;
import static io.restassured.RestAssured.given;

import com.amalitech.frontline.support.ApiPaths;
import com.amalitech.frontline.support.Buyer;
import com.amalitech.frontline.support.TicketSales;
import com.amalitech.frontline.support.TicketType;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

@Feature("Invalid claim requests")
class ClaimValidationTest {

  private static final int MAX_KEY_LENGTH = 255;
  private static final int MAX_NAME_LENGTH = 100;

  @RegisterExtension final TicketSales ticketSales = new TicketSales();

  @Test
  @DisplayName("TC-CL-10: A claim without an Idempotency-Key is refused")
  void missingKeyIsRefused() {
    TicketType ticketType = ticketSales.open(10);

    given(forTicketType(ticketType))
        .body(Buyer.AMA)
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .spec(badRequest("Missing required header: Idempotency-Key"));
  }

  @Test
  @DisplayName("TC-CL-11: A claim with a blank Idempotency-Key is refused")
  void blankKeyIsRefused() {
    TicketType ticketType = ticketSales.open(10);

    given(purchase(ticketType, ""))
        .body(Buyer.AMA)
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .spec(badRequest("Idempotency-Key must not be blank"));
  }

  @Test
  @DisplayName("TC-CL-12: An Idempotency-Key can have 255 characters but not 256")
  void keyLengthIsLimited() {
    TicketType ticketType = ticketSales.open(10);
    String longestKey = padded(newKey(), MAX_KEY_LENGTH);

    given(purchase(ticketType, longestKey))
        .body(Buyer.AMA)
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .statusCode(201)
        .spec(issuedClaim(ticketType, Buyer.AMA));
    given(purchase(ticketType, longestKey + "x"))
        .body(Buyer.AMA)
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .spec(badRequest("Idempotency-Key must be at most 255 characters"));
  }

  @Test
  @DisplayName("TC-CL-13: An invalid buyer is refused with every invalid field named")
  void invalidBuyerIsRefused() {
    TicketType ticketType = ticketSales.open(10);

    given(purchase(ticketType, newKey()))
        .body(new Buyer("", "nope"))
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .spec(invalidFields("buyerName", "buyerEmail"));
  }

  @Test
  @DisplayName("TC-CL-14: A buyer name can have 100 characters but not 101")
  void buyerNameLengthIsLimited() {
    TicketType ticketType = ticketSales.open(10);
    Buyer longestName = new Buyer(padded("Ama", MAX_NAME_LENGTH), Buyer.AMA.buyerEmail());
    Buyer tooLongName = new Buyer(longestName.buyerName() + "x", Buyer.AMA.buyerEmail());

    given(purchase(ticketType, newKey()))
        .body(longestName)
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .statusCode(201)
        .spec(issuedClaim(ticketType, longestName));
    given(purchase(ticketType, newKey()))
        .body(tooLongName)
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .spec(invalidFields("buyerName"));
  }

  @Test
  @DisplayName("TC-CL-21: A claim with broken JSON is refused")
  void brokenJsonIsRefused() {
    TicketType ticketType = ticketSales.open(10);

    given(purchase(ticketType, newKey()))
        .body("{bad")
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .spec(badRequest("Request body is missing or not valid JSON"));
  }

  private static String padded(String start, int length) {
    return start + "x".repeat(length - start.length());
  }
}

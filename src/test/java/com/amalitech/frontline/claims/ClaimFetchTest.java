package com.amalitech.frontline.claims;

import static com.amalitech.frontline.support.ApiExpectations.badRequest;
import static com.amalitech.frontline.support.ApiExpectations.issuedClaim;
import static com.amalitech.frontline.support.ApiExpectations.notFound;
import static com.amalitech.frontline.support.ApiRequests.UNKNOWN_ID;
import static com.amalitech.frontline.support.ApiRequests.forClaim;
import static com.amalitech.frontline.support.ApiRequests.forTicketType;
import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.amalitech.frontline.support.ApiPaths;
import com.amalitech.frontline.support.Buyer;
import com.amalitech.frontline.support.Claim;
import com.amalitech.frontline.support.Purchases;
import com.amalitech.frontline.support.TicketSales;
import com.amalitech.frontline.support.TicketType;
import io.qameta.allure.Feature;
import io.restassured.http.ContentType;
import io.restassured.http.Method;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@Feature("Fetching a claim")
class ClaimFetchTest {

  @RegisterExtension final TicketSales ticketSales = new TicketSales();

  @Test
  @DisplayName("TC-CL-17: An issued claim can be fetched")
  void issuedClaimCanBeFetched() {
    TicketType ticketType = ticketSales.open(10);
    Claim issued = Purchases.issue(ticketType);

    assertEquals(issued, fetch(ticketType, issued));
  }

  @Test
  @DisplayName("TC-CL-18: An unknown claim is not found")
  void unknownClaimIsNotFound() {
    TicketType ticketType = ticketSales.open(10);

    given(forClaim(ticketType, UNKNOWN_ID))
        .when()
        .get(ApiPaths.CLAIM)
        .then()
        .spec(notFound("Claim " + UNKNOWN_ID + " not found"));
  }

  @Test
  @DisplayName("TC-CL-19: A claim is not found under another ticket type")
  void claimIsNotFoundUnderAnotherTicketType() {
    TicketType ticketType = ticketSales.open(10);
    TicketType otherTicketType = ticketSales.openForSameEvent(ticketType, 10);
    Claim issued = Purchases.issue(ticketType);

    given(forClaim(otherTicketType, issued.id()))
        .when()
        .get(ApiPaths.CLAIM)
        .then()
        .spec(notFound("Claim " + issued.id() + " not found"));
  }

  @Test
  @DisplayName("TC-CL-20: A claim id that is not a number is refused")
  void claimIdThatIsNotANumberIsRefused() {
    TicketType ticketType = ticketSales.open(10);

    given(forTicketType(ticketType))
        .pathParam("claimId", "abc")
        .when()
        .get(ApiPaths.CLAIM)
        .then()
        .spec(badRequest("Invalid value for 'claimId'"));
  }

  @ParameterizedTest(name = "({0})")
  @DisplayName("TC-CL-22: A claim cannot be changed or deleted directly")
  @EnumSource(
      value = Method.class,
      names = {"PUT", "DELETE"})
  void claimCannotBeChangedOrDeletedDirectly(Method method) {
    TicketType ticketType = ticketSales.open(10);
    Claim issued = Purchases.issue(ticketType);

    given(forClaim(ticketType, issued.id()))
        .body(Buyer.KOFI)
        .when()
        .request(method, ApiPaths.CLAIM)
        .then()
        .statusCode(405)
        .contentType(ContentType.JSON)
        .header("Allow", "GET");
    assertEquals(issued, fetch(ticketType, issued));
  }

  private static Claim fetch(TicketType ticketType, Claim claim) {
    return given(forClaim(ticketType, claim.id()))
        .when()
        .get(ApiPaths.CLAIM)
        .then()
        .statusCode(200)
        .spec(issuedClaim(ticketType, Buyer.AMA))
        .extract()
        .as(Claim.class);
  }
}

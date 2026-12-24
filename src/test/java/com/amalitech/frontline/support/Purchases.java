package com.amalitech.frontline.support;

import static io.restassured.RestAssured.given;

/** Buys tickets for tests whose starting point is a claim that already exists. */
public final class Purchases {

  private Purchases() {}

  public static Claim issue(TicketType ticketType, String idempotencyKey, Buyer buyer) {
    return given(ApiRequests.purchase(ticketType, idempotencyKey))
        .body(buyer)
        .when()
        .post(ApiPaths.CLAIMS)
        .then()
        .statusCode(201)
        .extract()
        .as(Claim.class);
  }

  public static Claim issue(TicketType ticketType) {
    return issue(ticketType, ApiRequests.newKey(), Buyer.AMA);
  }

  public static Claim issueThenCancel(TicketType ticketType, String idempotencyKey) {
    Claim claim = issue(ticketType, idempotencyKey, Buyer.AMA);
    return given(ApiRequests.forClaim(ticketType, claim.id()))
        .body(new CancelRequest(claim.buyerEmail()))
        .when()
        .post(ApiPaths.CANCEL_CLAIM)
        .then()
        .statusCode(200)
        .extract()
        .as(Claim.class);
  }
}

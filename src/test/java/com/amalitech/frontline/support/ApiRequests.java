package com.amalitech.frontline.support;

import static io.restassured.config.HttpClientConfig.httpClientConfig;
import static io.restassured.config.JsonConfig.jsonConfig;

import io.qameta.allure.restassured.AllureRestAssured;
import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.path.json.config.JsonPathConfig.NumberReturnType;
import io.restassured.specification.RequestSpecification;
import java.util.UUID;

/** Builds the requests the tests send. The API address comes from the BASE_URL variable. */
public final class ApiRequests {

  public static final String IDEMPOTENCY_KEY = "Idempotency-Key";
  // No record ever gets this id, because the API numbers records from 1 and keeps them in memory.
  public static final long UNKNOWN_ID = 999_999_999L;

  private static final int HTTP_TIMEOUT_MILLIS = 10_000;
  // Read once, because a whole run tests one API.
  private static final String BASE_URL =
      System.getenv().getOrDefault("BASE_URL", "http://localhost:8080");

  private ApiRequests() {}

  public static RequestSpecification json() {
    return unreportedJson().addFilter(new AllureRestAssured()).build();
  }

  public static RequestSpecification forTicketType(TicketType ticketType) {
    return json()
        .pathParam("eventId", ticketType.eventId())
        .pathParam("ticketTypeId", ticketType.id());
  }

  public static RequestSpecification forClaim(TicketType ticketType, long claimId) {
    return forTicketType(ticketType).pathParam("claimId", claimId);
  }

  public static RequestSpecification purchase(TicketType ticketType, String idempotencyKey) {
    return forTicketType(ticketType).header(IDEMPOTENCY_KEY, idempotencyKey);
  }

  /** For requests sent from other threads, where Allure has no running test to attach to. */
  public static RequestSpecification purchaseFromOtherThread(
      TicketType ticketType, String idempotencyKey) {
    return unreportedJson()
        .addPathParam("eventId", ticketType.eventId())
        .addPathParam("ticketTypeId", ticketType.id())
        .addHeader(IDEMPOTENCY_KEY, idempotencyKey)
        .build();
  }

  public static String newKey() {
    return UUID.randomUUID().toString();
  }

  private static RequestSpecBuilder unreportedJson() {
    return new RequestSpecBuilder()
        .setBaseUri(BASE_URL)
        .setContentType(ContentType.JSON)
        .setConfig(
            RestAssured.config()
                .jsonConfig(jsonConfig().numberReturnType(NumberReturnType.BIG_DECIMAL))
                .httpClient(
                    httpClientConfig()
                        .setParam("http.connection.timeout", HTTP_TIMEOUT_MILLIS)
                        .setParam("http.socket.timeout", HTTP_TIMEOUT_MILLIS)));
  }
}

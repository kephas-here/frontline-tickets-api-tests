package com.amalitech.frontline.claims;

import static com.amalitech.frontline.support.ApiRequests.newKey;
import static com.amalitech.frontline.support.ApiRequests.purchaseFromOtherThread;
import static io.restassured.RestAssured.given;
import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.amalitech.frontline.support.ApiPaths;
import com.amalitech.frontline.support.ApiRequests;
import com.amalitech.frontline.support.Buyer;
import com.amalitech.frontline.support.TicketSales;
import com.amalitech.frontline.support.TicketType;
import io.qameta.allure.Allure;
import io.qameta.allure.Feature;
import io.restassured.response.Response;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

@Tag("race")
@Feature("Claims at the same moment")
class ClaimConcurrencyTest {

  private static final int REQUEST_COUNT = 20;
  private static final int RESPONSE_TIMEOUT_SECONDS = 30;
  // One round can miss a race: with the API lock removed, about 1 round in 6 oversold.
  private static final int ROUND_COUNT = 30;

  @RegisterExtension final TicketSales ticketSales = new TicketSales();

  @Test
  @DisplayName("TC-CL-04: Twenty retries at once issue one ticket")
  void simultaneousRetriesIssueOneTicket() throws Exception {
    TicketType ticketType = ticketSales.open(REQUEST_COUNT);

    List<Response> responses =
        claimAtOnce(ticketType, Collections.nCopies(REQUEST_COUNT, newKey()));

    assertEquals(Map.of(201, 1L, 200, REQUEST_COUNT - 1L), countByStatus(responses));
    long distinctClaims =
        responses.stream().map(response -> response.jsonPath().getLong("id")).distinct().count();
    assertEquals(1, distinctClaims);
  }

  @Test
  @DisplayName("TC-CL-05: Twenty buyers at once cannot oversell the last ticket")
  void simultaneousBuyersCannotOversellLastTicket() throws Exception {
    for (int round = 1; round <= ROUND_COUNT; round++) {
      TicketType ticketType = ticketSales.open(1);
      List<String> keys = Stream.generate(ApiRequests::newKey).limit(REQUEST_COUNT).toList();

      List<Response> responses = claimAtOnce(ticketType, keys);

      assertEquals(
          Map.of(201, 1L, 409, REQUEST_COUNT - 1L), countByStatus(responses), "Round " + round);
    }
  }

  /** Holds every request at a latch so they are released together. */
  private static List<Response> claimAtOnce(TicketType ticketType, List<String> keys)
      throws Exception {
    CountDownLatch startSignal = new CountDownLatch(1);
    List<Future<Response>> pending = new ArrayList<>();
    List<Response> responses = new ArrayList<>();
    try (ExecutorService buyers = Executors.newFixedThreadPool(keys.size())) {
      for (String key : keys) {
        pending.add(
            buyers.submit(
                () -> {
                  startSignal.await();
                  return claim(ticketType, key);
                }));
      }
      startSignal.countDown();
      for (Future<Response> response : pending) {
        responses.add(response.get(RESPONSE_TIMEOUT_SECONDS, TimeUnit.SECONDS));
      }
    }
    attachToReport(responses);
    return responses;
  }

  private static Response claim(TicketType ticketType, String key) {
    return given(purchaseFromOtherThread(ticketType, key))
        .body(Buyer.AMA)
        .when()
        .post(ApiPaths.CLAIMS);
  }

  private static Map<Integer, Long> countByStatus(List<Response> responses) {
    return responses.stream().collect(groupingBy(Response::statusCode, counting()));
  }

  private static void attachToReport(List<Response> responses) {
    String summary =
        responses.stream()
            .map(response -> response.statusCode() + " " + response.asString())
            .collect(Collectors.joining(System.lineSeparator()));
    Allure.attachment("Responses", summary);
  }
}

package perf;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;

import io.gatling.javaapi.core.*;
import io.gatling.javaapi.http.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Load test for the Dynamic Pricing Engine.
 *
 * Run (app must already be running):
 *   mvn gatling:test -DbaseUrl=http://localhost:8080 -Dreaders=50 -Dwriters=5 -DdurationSec=120
 *
 * WARNING: this creates real rows (a flight, a fare class and many bookings) and
 * publishes Kafka events. Point it at a dev/test database, not production.
 */
public class PricingEngineSimulation extends Simulation {

  private static final String BASE_URL = System.getProperty("baseUrl", "http://localhost:8080");
  private static final int READERS = Integer.getInteger("readers", 50);   // GET requests per second
  private static final int WRITERS = Integer.getInteger("writers", 5);    // POST /bookings per second
  private static final int DURATION_SEC = Integer.getInteger("durationSec", 120);
  private static final int RAMP_SEC = Integer.getInteger("rampSec", 20);

  private final long flightId;
  private final long fareClassId;

  // Seed test data once, before the load starts, using plain Java HTTP.
  {
    try {
      HttpClient client = HttpClient.newHttpClient();

      String flightJson = String.format(
          "{\"flightNumber\":\"GAT%d\",\"origin\":\"DEL\",\"destination\":\"BOM\","
              + "\"departureTime\":\"%s\",\"capacity\":1000000}",
          System.currentTimeMillis(), LocalDateTime.now().plusDays(10).withNano(0));
      flightId = postAndExtractId(client, "/flights", flightJson);

      String fareJson = String.format(
          "{\"flightId\":%d,\"name\":\"ECONOMY\",\"price\":100.0,\"capacityLimit\":1000000}",
          flightId);
      fareClassId = postAndExtractId(client, "/fare-classes", fareJson);

      System.out.printf("Seeded flightId=%d fareClassId=%d%n", flightId, fareClassId);
    } catch (Exception e) {
      throw new IllegalStateException(
          "Could not seed test data at " + BASE_URL + " - is the app running?", e);
    }
  }

  private static long postAndExtractId(HttpClient client, String path, String json) throws Exception {
    HttpRequest req = HttpRequest.newBuilder(URI.create(BASE_URL + path))
        .header("Content-Type", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(json))
        .build();
    HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
    if (res.statusCode() != 200) {
      throw new IllegalStateException("POST " + path + " -> " + res.statusCode() + ": " + res.body());
    }
    Matcher m = Pattern.compile("\"id\"\\s*:\\s*(\\d+)").matcher(res.body());
    if (!m.find()) throw new IllegalStateException("No id in response: " + res.body());
    return Long.parseLong(m.group(1));
  }

  private final HttpProtocolBuilder protocol = http
      .baseUrl(BASE_URL)
      .acceptHeader("application/json")
      .contentTypeHeader("application/json");

  // Read-heavy traffic: price lookups (hits Redis cache + DB) and flight listing.
  private final ScenarioBuilder readScenario = scenario("Read traffic")
      .exec(http("GET /pricing")
          .get("/pricing")
          .queryParam("flightId", String.valueOf(flightId))
          .queryParam("fareClassId", String.valueOf(fareClassId))
          .check(status().is(200)))
      .exec(http("GET /flights/{id}")
          .get("/flights/" + flightId)
          .check(status().is(200)));

  // Write traffic: bookings (DB insert + Kafka publish).
  private final ScenarioBuilder writeScenario = scenario("Booking traffic")
      .exec(http("POST /bookings")
          .post("/bookings")
          .body(StringBody(session -> String.format(
              "{\"flightId\":%d,\"fareClassId\":%d,\"customerId\":\"cust-%d\"}",
              flightId, fareClassId, session.userId())))
          .check(status().is(200)));

  {
    setUp(
        readScenario.injectOpen(
            rampUsersPerSec(1).to(READERS).during(RAMP_SEC),
            constantUsersPerSec(READERS).during(DURATION_SEC)),
        writeScenario.injectOpen(
            rampUsersPerSec(1).to(WRITERS).during(RAMP_SEC),
            constantUsersPerSec(WRITERS).during(DURATION_SEC)))
        .protocols(protocol)
        .assertions(
            global().responseTime().percentile(95).lt(500),
            global().responseTime().percentile(99).lt(1000),
            global().successfulRequests().percent().gt(99.0));
  }
}

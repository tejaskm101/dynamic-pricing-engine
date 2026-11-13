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
 * Read-only test of GET /pricing, used to measure the effect of the Redis cache.
 * No bookings are created, so Kafka never invalidates the cache during the run.
 *
 * Run it twice - once with the app's cache enabled, once disabled - and compare:
 *   mvn gatling:test -Dsim=perf.PricingCacheSimulation -Drps=200 -DdurationSec=120
 */
public class PricingCacheSimulation extends Simulation {

  private static final String BASE_URL = System.getProperty("baseUrl", "http://localhost:8080");
  private static final int RPS = Integer.getInteger("rps", 200);
  private static final int DURATION_SEC = Integer.getInteger("durationSec", 120);
  private static final int RAMP_SEC = Integer.getInteger("rampSec", 20);

  private final long flightId;
  private final long fareClassId;

  {
    try {
      HttpClient client = HttpClient.newHttpClient();
      String flightJson = String.format(
          "{\"flightNumber\":\"CACHE%d\",\"origin\":\"DEL\",\"destination\":\"BOM\","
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
      .acceptHeader("application/json");

  private final ScenarioBuilder pricing = scenario("Pricing only")
      .exec(http("GET /pricing")
          .get("/pricing")
          .queryParam("flightId", String.valueOf(flightId))
          .queryParam("fareClassId", String.valueOf(fareClassId))
          .check(status().is(200)));

  {
    setUp(pricing.injectOpen(
            rampUsersPerSec(1).to(RPS).during(RAMP_SEC),
            constantUsersPerSec(RPS).during(DURATION_SEC)))
        .protocols(protocol)
        .assertions(global().successfulRequests().percent().gt(99.0));
  }
}

# Gatling load tests

Measures p50/p75/p95/p99 response times for the Dynamic Pricing Engine.

1. Start Postgres, Redis, Kafka and the app (`./mvnw spring-boot:run` from the repo root).
2. From this folder: `mvn gatling:test`
   Options: `-DbaseUrl=http://localhost:8080 -Dreaders=50 -Dwriters=5 -DdurationSec=120 -DrampSec=20`
3. Open the HTML report under `target/gatling/<run>/index.html`. p95/p99 are in the
   "Global" stats table. The run fails if p95 > 500 ms, p99 > 1000 ms or <99% succeed
   (edit the assertions in `PricingEngineSimulation`).

The test seeds its own flight + fare class and then creates many bookings, so use a dev database.

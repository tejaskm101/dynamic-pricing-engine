# Real-Time Dynamic Airline Pricing & Event-Driven Booking Engine

A backend system that dynamically calculates airline fares based on booking activity and flight conditions. The system combines a deterministic **Revenue Management / Yield Management-inspired pricing model** with **Redis caching** and **Apache Kafka** to provide fast pricing and automatically invalidate stale prices when bookings occur.

---

## 1. Project Overview

The system manages:

* Flights
* Fare classes
* Customer bookings
* Dynamic pricing

Instead of keeping a fixed price for every fare class, the system calculates the current price using four factors:

* **D — Demand Factor**
* **S — Seat Pressure**
* **T — Time Factor**
* **V — Booking Velocity**

The calculated price is cached in Redis. Whenever a booking is created, the application publishes a Kafka event. A Kafka consumer receives the event and invalidates the affected pricing cache, ensuring that the next pricing request calculates a fresh price.

### Core Flow

```text
Client
  │
  ├──────────────► Flight/Fare Class APIs
  │
  ├──────────────► Booking API
  │                       │
  │                       ▼
  │                 PostgreSQL
  │                       │
  │                       ▼
  │                Kafka Producer
  │                       │
  │                       ▼
  │                 Kafka Topic
  │                       │
  │                       ▼
  │                Kafka Consumer
  │                       │
  │                       ▼
  │                Redis Invalidation
  │
  └──────────────► Pricing API
                         │
                         ▼
                       Redis
                    HIT / MISS
                         │
                         ▼
                  PricingService
                         │
                         ▼
                 Dynamic Price
```

---

# 2. Technology Stack

| Technology      | Purpose                         |
| --------------- | ------------------------------- |
| Java            | Core programming language       |
| Spring Boot     | Backend framework and REST APIs |
| Spring Data JPA | Database interaction            |
| PostgreSQL      | Persistent storage              |
| Redis           | Pricing cache                   |
| Apache Kafka    | Asynchronous booking events     |
| Maven           | Build and dependency management |
| Postman         | API testing                     |
| Git/GitHub      | Version control                 |

---

# 3. Project Structure

The project follows a layered Spring Boot architecture:

```text
src/main/java/com/example/DynamicPricingEngine/

├── config/
│   └── RedisConfig.java
│
├── controller/
│   ├── FlightController.java
│   ├── FareClassController.java
│   ├── BookingController.java
│   └── PricingController.java
│
├── dto/
│   ├── FareClassRequestDTO.java
│   └── PricingResponseDTO.java
│
├── entity/
│   ├── Flight.java
│   ├── FareClass.java
│   └── Booking.java
│
├── repository/
│   ├── FlightRepository.java
│   ├── FareClassRepository.java
│   └── BookingRepository.java
│
└── service/
    ├── PricingService.java
    ├── BookingService.java
    ├── PriceCacheService.java
    ├── BookingEventProducer.java
    └── BookingEventConsumer.java
```

---

# 4. Entity Layer

The entity layer represents the persistent data stored in PostgreSQL.

## Flight.java

Represents a flight.

Important fields:

```text
id
flightNumber
origin
destination
departureTime
capacity
```

### Important annotations

```java
@Entity
@Table(name = "flights")
```

`id` is generated automatically using:

```java
@GeneratedValue(strategy = GenerationType.IDENTITY)
```

`flightNumber` is:

```java
@Column(nullable = false, unique = true)
```

This ensures that every flight has a unique flight number.

---

## FareClass.java

Represents a fare category associated with a flight.

Important fields:

```text
id
flight
name
price
capacityLimit
```

The relationship with `Flight` is:

```java
@ManyToOne
@JoinColumn(name = "flight_id", nullable = false)
private Flight flight;
```

Therefore:

```text
One Flight
   │
   ├── Economy
   ├── Premium Economy
   ├── Business
   └── First
```

A fare class stores its own base price, which becomes the starting point for dynamic pricing.

### Example

```text
ECONOMY          → ₹5,000
PREMIUM_ECONOMY  → ₹7,500
BUSINESS         → ₹12,000
FIRST            → ₹20,000
```

`capacityLimit` represents the number of seats allocated to that fare class.

For this project, we intentionally do not enforce validation requiring the sum of fare-class capacities to equal the flight's total capacity.

---

## Booking.java

Represents a customer's booking.

A booking connects:

```text
Customer
   │
   ▼
Booking
   │
   ├── Flight
   └── FareClass
```

It also records the booking timestamp.

The timestamp is important because the pricing model uses recent bookings to calculate **booking velocity**.

---

# 5. Repository Layer

The repositories provide database access through Spring Data JPA.

## FlightRepository.java

Extends:

```java
JpaRepository<Flight, Long>
```

Provides standard operations such as:

```text
save()
findById()
findAll()
delete()
```

---

## FareClassRepository.java

Extends:

```java
JpaRepository<FareClass, Long>
```

Used to retrieve and persist fare classes.

---

## BookingRepository.java

Extends:

```java
JpaRepository<Booking, Long>
```

It also contains custom queries used by the pricing model.

The important operations are:

```text
countByFlightId()
countByFlightIdAndBookedAtAfter()
```

These allow the pricing engine to determine:

* Total bookings for a flight
* Number of bookings during the last 24 hours

---

# 6. DTO Layer

DTOs are used to control what enters and leaves the API instead of exposing every internal object directly.

## FareClassRequestDTO.java

Used when creating a fare class.

The client provides:

```json
{
    "flightId": 1,
    "name": "ECONOMY",
    "price": 5000.0,
    "capacityLimit": 50
}
```

The controller uses `flightId` to retrieve the actual `Flight` entity before creating the `FareClass`.

This avoids requiring the client to send an entire nested `Flight` object.

---

## PricingResponseDTO.java

This is the response returned by the pricing API.

It contains:

```text
flightId
fareClass
basePrice
demandFactor
seatPressure
timeFactor
bookingVelocity
finalPrice
```

Example:

```json
{
    "flightId": 1,
    "fareClass": "ECONOMY",
    "basePrice": 5000.0,
    "demandFactor": 0.0,
    "seatPressure": 0.0,
    "timeFactor": 0.6736,
    "bookingVelocity": 0.0,
    "finalPrice": 5673.61
}
```

The same DTO is also stored in Redis as the cached pricing object.

---

# 7. Controller Layer

Controllers expose the application's REST APIs.

## FlightController.java

Base path:

```text
/flights
```

### Create flight

```text
POST /flights
```

Accepts a `Flight` request body.

### Get all flights

```text
GET /flights
```

### Get flight by ID

```text
GET /flights/{id}
```

The controller delegates database operations to the repository.

---

## FareClassController.java

Base path:

```text
/fare-classes
```

### Create fare class

```text
POST /fare-classes
```

Request body:

```json
{
    "flightId": 1,
    "name": "ECONOMY",
    "price": 5000.0,
    "capacityLimit": 50
}
```

The controller:

1. Receives `FareClassRequestDTO`
2. Extracts `flightId`
3. Retrieves the corresponding `Flight`
4. Creates a `FareClass`
5. Associates the fare class with the flight
6. Saves it to PostgreSQL

### Get all fare classes

```text
GET /fare-classes
```

---

## BookingController.java

Base path:

```text
/bookings
```

### Create booking

```text
POST /bookings
```

Request:

```json
{
    "flightId": 1,
    "fareClassId": 1,
    "customerId": "demo-user-1"
}
```

The controller delegates the actual booking logic to `BookingService`.

### Get all bookings

```text
GET /bookings
```

---

## PricingController.java

Base path:

```text
/pricing
```

### Get current price

```text
GET /pricing?flightId=1&fareClassId=1
```

The controller calls:

```java
pricingService.calculatePrice(flightId, fareClassId)
```

and returns the resulting `PricingResponseDTO`.

---

# 8. Service Layer

The service layer contains the application's business logic.

## PricingService.java

This is the **core of the project**.

It calculates the four pricing factors and combines them to produce the final fare.

---

## D — Demand Factor

The system estimates expected bookings using a simple booking curve.

The curve changes according to the number of days remaining before departure:

```text
30+ days → 10%
20–29   → 20%
10–19   → 40%
5–9     → 60%
2–4     → 80%
<2      → 90%
```

Expected bookings:

```text
Expected Bookings = Flight Capacity × Booking Curve
```

Demand factor:

```text
D = Actual Bookings / Expected Bookings
```

Therefore, if actual bookings are growing faster than expected, `D` increases.

---

## S — Seat Pressure

Seat pressure measures how many seats have already been booked relative to the total flight capacity.

```text
S = Total Bookings / Flight Capacity
```

Example:

```text
100 seats
10 bookings

S = 10 / 100
  = 0.10
```

As more seats are booked, seat pressure increases.

---

## T — Time Factor

The time factor represents how close the flight is to departure.

The pricing window is defined as:

```text
30 days = 720 hours
```

Formula:

```text
T = 1 - (Hours Remaining / Pricing Window)
```

The result is constrained between `0` and `1`.

Therefore:

```text
30 days remaining → T = 0
15 days remaining → T ≈ 0.5
Departure         → T = 1
```

This means the system applies increasing time pressure as departure approaches.

---

## V — Booking Velocity

Booking velocity measures recent booking activity.

The system counts bookings made during the previous 24 hours:

```text
Recent Bookings = bookings in last 24 hours
```

Then:

```text
V = Recent Bookings / Flight Capacity
```

This allows the model to respond to a sudden increase in booking activity.

---

# 9. Final Pricing Formula

The four factors are combined using weighted coefficients:

```text
P = Base Price ×
    (1 + 0.4D + 0.3S + 0.2T + 0.1V)
```

Where:

```text
D = Demand Factor
S = Seat Pressure
T = Time Factor
V = Booking Velocity
```

The weights are:

| Factor           | Weight |
| ---------------- | -----: |
| Demand           |    0.4 |
| Seat Pressure    |    0.3 |
| Time             |    0.2 |
| Booking Velocity |    0.1 |

This is a **custom weighted-factor dynamic pricing model inspired by airline Revenue Management / Yield Management concepts**, rather than a direct implementation of a proprietary commercial algorithm.

---

# 10. PriceCacheService.java

`PriceCacheService` handles all interaction with Redis.

Redis keys follow this structure:

```text
price:{flightId}:{fareClassId}
```

Example:

```text
price:1:1
```

This represents the price for:

```text
Flight ID     = 1
Fare Class ID = 1
```

### Cache operations

#### Get price

```text
getPrice()
```

Checks whether a cached pricing response exists.

#### Cache price

```text
cachePrice()
```

Stores the `PricingResponseDTO` in Redis with a **60-second TTL**.

#### Invalidate price

```text
invalidatePrice()
```

Deletes the cached price.

---

# 11. RedisConfig.java

`RedisConfig` configures the Redis connection and serialization.

The keys use:

```text
StringRedisSerializer
```

The `PricingResponseDTO` is serialized into a JSON-compatible representation before being stored.

This is necessary because Redis stores serialized data rather than understanding arbitrary Java objects directly.

### Why not simply store `Double`?

Originally, the application cached only:

```text
Double price
```

Redis could therefore use a simple string-based serializer.

After introducing `PricingResponseDTO`, the cached object contains multiple fields:

```text
flightId
fareClass
basePrice
D
S
T
V
finalPrice
```

Therefore, an appropriate JSON serializer is required to convert the Java DTO into a representation Redis can store and retrieve.

---

# 12. BookingService.java

`BookingService` handles booking creation.

The workflow is:

```text
flightId
   ↓
Find Flight
   ↓
fareClassId
   ↓
Find FareClass
   ↓
Create Booking
   ↓
Save Booking
   ↓
Publish Kafka Event
```

After saving the booking:

```java
bookingEventProducer.publishBookingEvent(flightId);
```

is called.

This is important because creating a booking changes the data used by the pricing model.

Instead of directly recalculating the price, the application publishes an event and lets the Kafka consumer handle cache invalidation.

---

# 13. BookingEventProducer.java

The producer publishes booking events to Kafka.

The event is sent to:

```text
booking-events
```

The current event contains the flight ID.

Example:

```text
Booking created for flight: 1
```

The producer allows the booking workflow to remain decoupled from the pricing cache.

---

# 14. BookingEventConsumer.java

The consumer listens to:

```text
booking-events
```

using the consumer group:

```text
pricing-service
```

When a booking event is received:

```text
Booking created for flight: 1
```

the consumer extracts:

```text
flightId = 1
```

It then invalidates the cached prices for the fare classes associated with that flight.

Conceptually:

```text
Booking Event
     ↓
Kafka Consumer
     ↓
Extract Flight ID
     ↓
Invalidate Redis prices
     ↓
Next /pricing request
     ↓
Recalculate price
```

The consumer currently invalidates fare-class IDs `1` through `4`, matching the four fare classes used in the project.

---

# 15. Why Kafka Is Used

Without Kafka, the booking service could directly call the cache service:

```text
BookingService
     ↓
PriceCacheService
```

With Kafka:

```text
BookingService
     ↓
Kafka Producer
     ↓
booking-events
     ↓
BookingEventConsumer
     ↓
PriceCacheService
```

This introduces an **event-driven architecture**.

The booking service only needs to publish the event. The pricing side independently reacts to that event.

For this project, Kafka demonstrates asynchronous communication and decoupling between booking and pricing components.

---

# 16. Complete End-to-End Flow

This is the most important flow to understand for an interview.

### Initial price request

```text
GET /pricing
      ↓
Check Redis
      ↓
Cache MISS
      ↓
PricingService
      ↓
Calculate D, S, T, V
      ↓
Calculate P
      ↓
Create PricingResponseDTO
      ↓
Store in Redis
      ↓
Return price
```

### Second price request

```text
GET /pricing
      ↓
Check Redis
      ↓
Cache HIT
      ↓
Return cached PricingResponseDTO
```

No pricing calculation is required.

### Booking

```text
POST /bookings
      ↓
BookingService
      ↓
Save booking to PostgreSQL
      ↓
Publish booking event
      ↓
Kafka
      ↓
BookingEventConsumer
      ↓
Invalidate Redis cache
```

### Price after booking

```text
GET /pricing
      ↓
Redis MISS
      ↓
PricingService
      ↓
Booking count has changed
      ↓
D, S and V change
      ↓
New price calculated
      ↓
New DTO cached
      ↓
Return higher/different price
```

---

# 17. Demo Scenario

The final demonstration uses:

```text
Flight:
DA101
Kolkata → Mumbai
Capacity: 100
```

Fare classes:

```text
Economy          → ₹5,000
Premium Economy  → ₹7,500
Business         → ₹12,000
First            → ₹20,000
```

### Step 1 — Initial pricing

```text
GET /pricing?flightId=1&fareClassId=1
```

With no bookings:

```text
D = 0
S = 0
V = 0
T > 0
```

The time factor still contributes because the flight is within the 30-day pricing window.

### Step 2 — Redis cache hit

Send the same request again.

The cached `PricingResponseDTO` is returned from Redis.

### Step 3 — Create booking

```text
POST /bookings
```

```json
{
    "flightId": 1,
    "fareClassId": 1,
    "customerId": "demo-user-1"
}
```

### Step 4 — Kafka invalidation

The booking event travels through Kafka:

```text
Producer → booking-events → Consumer
```

The consumer removes the cached pricing data.

### Step 5 — Request price again

```text
GET /pricing?flightId=1&fareClassId=1
```

Redis misses because the previous price was invalidated.

The pricing service recalculates the price using the updated booking information.

The result is a new price.

---

# 18. Interview Questions to Remember

### Why Redis?

To avoid recalculating the same price repeatedly and provide low-latency access to frequently requested pricing data.

### Why TTL?

A cached price should not remain indefinitely. The 60-second TTL provides automatic expiration even when no booking event occurs.

### Why Kafka?

To communicate booking events asynchronously and decouple the booking workflow from pricing-cache invalidation.

### Why invalidate the cache after a booking?

Because a booking changes the inputs to the pricing model. Returning the old cached price would therefore produce stale pricing information.

### Why use DTOs?

DTOs provide a controlled representation of API data and allow the cached pricing object to contain exactly the information needed by the client.

### Why does a booking increase the price?

A booking can increase demand, seat pressure, and booking velocity. Since these factors have positive weights in the pricing formula, the resulting price can increase.

### Is this a commercial airline pricing algorithm?

No. It is a simplified custom implementation inspired by **airline Revenue Management / Yield Management** concepts.

### Why not use GenAI for the price calculation?

The pricing formula is deterministic and predictable. Introducing GenAI into the core calculation would make the pricing behavior less deterministic and harder to control. The project is intentionally focused on backend engineering rather than adding GenAI unnecessarily.

---

# 19. Key Things to Remember Before an Interview

If asked to explain the project in one minute:

> "I built a backend dynamic airline pricing engine using Java and Spring Boot. The system calculates fares using a weighted model based on demand, seat pressure, time to departure, and booking velocity. I used PostgreSQL with JPA for persistent flight, fare-class, and booking data, and Redis to cache pricing responses for low-latency access. When a booking is created, the system publishes an event to Kafka. A Kafka consumer receives that event and invalidates the relevant Redis pricing cache, so the next request recalculates the price using the updated booking state. The project demonstrates REST APIs, database persistence, caching, event-driven architecture, and dynamic pricing logic in one backend system."

---

# 20. Architecture at a Glance

```text
                       CLIENT
                         │
                         ▼
                 ┌───────────────┐
                 │ Spring Boot   │
                 │ REST APIs     │
                 └───────┬───────┘
                         │
              ┌──────────┴──────────┐
              │                     │
              ▼                     ▼
      ┌──────────────┐      ┌───────────────┐
      │ PostgreSQL   │      │ PricingService│
      │              │      └───────┬───────┘
      │ Flights      │              │
      │ Fare Classes │              ▼
      │ Bookings     │        ┌───────────┐
      └──────────────┘        │   Redis   │
                              │ Price DTO │
                              └───────────┘

Booking Flow:

Booking API
     │
     ▼
BookingService
     │
     ├──────────────► PostgreSQL
     │
     ▼
Kafka Producer
     │
     ▼
booking-events
     │
     ▼
Kafka Consumer
     │
     ▼
PriceCacheService
     │
     ▼
Redis Cache Invalidation
```

---

## Project Status

```text
Spring Boot + Maven       ✅
PostgreSQL + JPA          ✅
Flight/FareClass/Booking  ✅
REST APIs                 ✅
Pricing Model             ✅
PricingService            ✅
Redis Caching             ✅
Kafka Events              ✅
Final Integration Demo    ✅
Documentation             🔄
```

The core project is intentionally **backend-focused**. It does not attempt to be a production-grade airline reservation system; the objective is to demonstrate clean backend engineering concepts including dynamic pricing, persistence, caching, asynchronous events, and service-layer design.

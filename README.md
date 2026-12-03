# FinTech Cloud-Native Modernization Demo

A runnable companion to [*Modernizing Legacy Systems to Cloud-Native in
FinTech*](https://medium.com/@sahoo.samir) — the patterns from that article,
as code you can actually run and break.

It's a four-service system that "strangles" a legacy settlement monolith one
capability (payments) at a time, using the same patterns the article argues
for: Strangler Fig, Anti-Corruption Layer, Saga, Outbox, and Event Sourcing /
CQRS — plus idempotency and a circuit breaker, because a payments demo
without either would be dishonest about what FinTech modernization actually
requires.

## Architecture

```mermaid
flowchart LR
    client((Client))

    subgraph new["Cloud-native (new)"]
        gateway["strangler-gateway<br/>:8080"]
        payment["payment-service<br/>:8082"]
        notification["notification-service<br/>:8083"]
    end

    subgraph old["Legacy (unmigrated)"]
        legacy["legacy-settlement-service<br/>:8081"]
    end

    client -->|"POST /payments"| gateway
    client -->|"POST /settlements"| gateway
    gateway -->|"routes: migrated capability"| payment
    gateway -->|"routes: everything else"| legacy
    payment -->|"ACL: GET /accounts/:id<br/>(circuit breaker)"| legacy
    payment -.->|"outbox relay: POST /events/ledger<br/>(polls every 2s)"| notification
```

The gateway's routing table *is* the migration plan: `/payments/**` goes to
the new service, everything else still goes straight to the legacy monolith,
untouched. As more capability migrates, more routes get added above the
catch-all — the catch-all itself never changes, its traffic share just shrinks.

## Where each pattern lives

| Pattern | Code |
|---|---|
| Strangler Fig | `strangler-gateway/.../config/GatewayRoutesConfig.java` |
| Anti-Corruption Layer | `payment-service/.../legacy/` (`LegacyAccountAdapter`, `LegacyAccountClient`) |
| Circuit Breaker | `LegacyAccountClient.fetchAccount()` — `@CircuitBreaker`, config in `payment-service/application.yml` |
| Idempotency | `payment-service/.../domain/Reservation.java` (unique key) + `PaymentSagaOrchestrator.initiate()` |
| Available-funds check | `PaymentSagaOrchestrator.initiate()` + `ReservationRepository.sumHeldAmountCents()` |
| Idempotent consumer | `notification-service/.../NotificationController.java` (deduplicates on `reservationId`) |
| Saga (orchestration) | `payment-service/.../saga/PaymentSagaOrchestrator.java` + `PaymentSagaSteps.java` |
| Outbox Pattern | `PaymentSagaSteps.settle()` (ledger + outbox row, one transaction) + `outbox/OutboxRelay.java` |
| Event Sourcing / CQRS | `payment-service/.../ledger/` — `LedgerEvent` (write side), `LedgerProjectionService.replayBalance()` (read side) |
| Correlation IDs | `CorrelationIdGlobalFilter` (gateway) / `CorrelationIdFilter` (payment-service) — propagated via `RestClientConfig` |
| Database per Service | Each module has its own in-memory H2 instance |

Patterns from the article that are **out of scope** here on purpose (this is
the "focused core" demo, not the comprehensive one): service mesh / mTLS,
canary deployment automation, a real message broker (Kafka) in place of the
HTTP relay, and a separate physical read-store for CQRS. The article covers
what each of those buys you and what it costs.

## Prerequisites

- Java 17+
- Maven 3.9+ (or use the included `./mvnw` wrapper)
- Docker + Docker Compose (optional, for the one-command run)

## Run it

**Option A — Maven, four terminals:**

```bash
./mvnw -pl legacy-settlement-service spring-boot:run
./mvnw -pl notification-service spring-boot:run
./mvnw -pl payment-service spring-boot:run
./mvnw -pl strangler-gateway spring-boot:run
```

**Option B — Docker Compose, one terminal:**

```bash
docker compose up --build
```

Either way you end up with: gateway on `8080`, legacy service on `8081`,
payment-service on `8082`, notification-service on `8083`.

## Walkthrough

**1. Unmigrated capability — routed straight to legacy:**

```bash
curl -i -X POST http://localhost:8080/settlements \
  -H "Content-Type: application/json" \
  -d '{"acctId":"ACC-1001","amt":2500}'
# Response header X-Strangler-Route: legacy
```

**2. Migrated capability — a full payment saga:**

```bash
curl -i -X POST http://localhost:8080/payments \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-key-1" \
  -d '{"accountId":"ACC-1001","amountCents":5000,"currency":"USD"}'
# Response header X-Strangler-Route: migrated: {"status":"SETTLED", ...}
```

Wait ~2 seconds for the outbox relay to fire, then check the downstream,
decoupled consumer:

```bash
curl http://localhost:8083/notifications
```

And the balance, computed live by replaying ledger events rather than read
from a stored column:

```bash
curl http://localhost:8082/ledger/ACC-1001/balance
curl http://localhost:8082/ledger/ACC-1001/events
```

**3. Retry the same request — idempotency:**

```bash
curl -i -X POST http://localhost:8080/payments \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-key-1" \
  -d '{"accountId":"ACC-1001","amountCents":5000,"currency":"USD"}'
# {"status":"DUPLICATE", ...} - no second reservation, no second posting
```

Reusing a key for a *different* payment is a client bug, and is rejected:

```bash
curl -i -X POST http://localhost:8080/payments \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-key-1" \
  -d '{"accountId":"ACC-1001","amountCents":6000,"currency":"USD"}'
# 422 IDEMPOTENCY_KEY_REUSED
```

**4. Insufficient funds:**

```bash
curl -i -X POST http://localhost:8080/payments \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-key-2" \
  -d '{"accountId":"ACC-1002","amountCents":999999999,"currency":"USD"}'
# 422 INSUFFICIENT_FUNDS
```

Available funds are the legacy balance minus what payment-service already
holds (reserved or settled), because legacy never learns about these payments.
On a fresh start, `ACC-1002` has 120000 cents: pay `100000`, then `50000` with
a new key, and the second returns `422`. The check-and-reserve step is guarded
by an in-memory per-account lock, which is enough for one instance only.

**5. Saga compensation** (amount `99999` is a sentinel that fails the settle
step on purpose, so you can see the compensating action instead of just
reading about it):

```bash
curl -i -X POST http://localhost:8080/payments \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-key-3" \
  -d '{"accountId":"ACC-1001","amountCents":99999,"currency":"USD"}'
# {"status":"FAILED", "message":"Settlement failed; reservation released"}
curl http://localhost:8082/ledger/ACC-1001/events
# RESERVATION_CREATED, then RESERVATION_RELEASED - no POSTING_CREATED, no outbox event
```

**6. Circuit breaker** — stop `legacy-settlement-service`, then retry a
payment a few times in a row. The first calls fail slowly; after the failure
threshold trips, subsequent calls fail fast with `503
ACCOUNT_SERVICE_UNAVAILABLE` instead of hanging. Check the breaker's state:

```bash
curl http://localhost:8082/actuator/circuitbreakers
```

## Tests

```bash
./mvnw test
```

`PaymentSagaOrchestratorTest` covers the idempotency, insufficient-funds, and
compensation branches in isolation; `PaymentControllerIntegrationTest`
exercises idempotency, key reuse, and overspending (including concurrent
requests) through the real HTTP layer; `NotificationControllerTest` covers
redelivery.

## License

MIT — see [LICENSE](LICENSE).

---

Companion to the article series on FinTech cloud-native modernization by
[Samir Kumar Sahoo](https://www.linkedin.com/in/samirksahoo/), Principal
Architect.

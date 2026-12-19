# account-guard

[![CI](https://github.com/fabiomp-filho/account-guard/actions/workflows/ci.yml/badge.svg)](https://github.com/fabiomp-filho/account-guard/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 3.5](https://img.shields.io/badge/Spring%20Boot-3.5-brightgreen)

Distributed authentication with login risk analysis, built with Java 21 and Spring Boot 3.

Two services talk through Kafka: **auth-service** signs users in and issues JWTs,
**risk-service** watches every successful login and flags new devices and IP changes,
the way identity platforms protect accounts from takeover.

```mermaid
flowchart LR
    client([Client app])
    subgraph auth-service
        A[REST API] --> PG[(PostgreSQL<br/>users)]
        A --> R[(Redis<br/>refresh tokens<br/>failed attempts)]
    end
    subgraph risk-service
        L[Kafka listener] --> M[(MongoDB<br/>devices<br/>assessments)]
        Q[REST API] --> M
    end
    client -- login / refresh --> A
    A -- auth.login-succeeded --> K{{Kafka}}
    K --> L
    client -- Bearer JWT --> Q
    Q -. JWKS .-> A
```

## Stack

| Concern        | Choice                                                         |
|----------------|----------------------------------------------------------------|
| Language       | Java 21 (records, virtual threads)                             |
| Framework      | Spring Boot 3.5, Spring Security, OAuth2 Resource Server       |
| Messaging      | Apache Kafka (KRaft), dead-letter topic                        |
| Storage        | PostgreSQL + Flyway, Redis, MongoDB                            |
| Observability  | Actuator, Micrometer, Prometheus endpoint, OpenTelemetry + Jaeger |
| Tests          | JUnit 5, Mockito, AssertJ, Testcontainers, Awaitility          |
| Delivery       | Docker multi-stage build, Docker Compose, GitHub Actions       |

## Architecture

Each service follows the same layered layout:

```
api/             REST controllers, request/response DTOs, error handling
application/     use cases (one service class per business flow)
domain/          entities and business rules
infrastructure/  persistence, security, Redis, Kafka
```

Dependencies point inward: `api → application → domain`, with `application` using
`infrastructure` components directly. No ports and adapters on purpose: two small
services do not need the extra indirection.

### Key decisions

- **Stateless access tokens, stateful refresh tokens.** Access tokens are short-lived
  JWTs signed with RS256. Refresh tokens are opaque, stored in Redis with a TTL and
  **rotated** on every use (`GETDEL`), so a stolen token works at most once.
- **Local token validation.** risk-service validates JWTs with the public key from
  `/.well-known/jwks.json`; it never calls auth-service per request.
- **Brute-force protection.** Failed logins are counted per email in Redis. After 5
  failures the account is locked for 15 minutes and the API answers `429` with
  `Retry-After`. The key expires on its own, so no cleanup job is needed.
- **Event contract, not shared code.** Each service owns its copy of
  `LoginSucceededEvent`; the consumer ignores unknown fields so the producer can
  evolve freely. Events are keyed by user id to keep per-user ordering.
- **At-least-once and idempotent.** The consumer stores the `eventId` with a unique
  index and skips redelivered events. Failing records are retried 3 times and then
  sent to `auth.login-succeeded.DLT` so a poison message never blocks a partition.
- **Pure risk rules.** `RiskPolicy` has no framework code:
  new device → `HIGH`, known device from another IP → `MEDIUM`, otherwise `LOW`.
- **One trace across the Kafka hop.** Micrometer Tracing with the OpenTelemetry bridge
  puts the trace context in a `traceparent` Kafka header, so the HTTP login, the
  published event and its consumption in risk-service show up as a single trace in
  Jaeger. Logs carry the same `traceId` and `spanId`.
  Every HTTP response returns the trace id in an `X-Trace-Id` header, including 401
  and 403 errors, so a client report can be matched to its trace. Only the trace id
  is exposed; span ids and internal details stay server-side.
- **Virtual threads** are enabled in both services (`spring.threads.virtual.enabled`).

### Known trade-offs

- The login event is published after authentication without a transactional outbox:
  login has no database write to couple it with, and a broker outage must not block
  sign-in. A lost event means one login is not assessed.
- The RSA signing key is generated at startup to keep local setup at zero steps.
  In production it would come from a secret store, with key rotation through JWKS.

## Running locally

Requirements: Docker. To run outside Docker, Java 21 and Maven.

```bash
docker compose up --build
```

| Service      | URL                    |
|--------------|------------------------|
| auth-service | http://localhost:8081  |
| risk-service | http://localhost:8082  |
| Jaeger UI    | http://localhost:16686 |

### Kubernetes (kind)

```bash
kind create cluster --name account-guard
docker build --build-arg SERVICE=auth-service -t account-guard/auth-service:latest .
docker build --build-arg SERVICE=risk-service -t account-guard/risk-service:latest .
kind load docker-image account-guard/auth-service:latest account-guard/risk-service:latest --name account-guard

kubectl apply -k k8s/
kubectl -n account-guard port-forward svc/auth-service 8081:8081
kubectl -n account-guard port-forward svc/risk-service 8082:8082
kubectl -n account-guard port-forward svc/jaeger 16686:16686
```

The manifests in `k8s/` run each service with startup, liveness and readiness probes
and resource limits. risk-service runs 2 replicas that split the topic's partitions
through the consumer group. auth-service stays at 1 replica because its signing key
lives in memory; scaling it needs a shared key from a Secret first. Backing services
are single-node and ephemeral, for local use only.

### Try it

```bash
# Register
curl -s -X POST localhost:8081/api/v1/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"jane@example.com","password":"s3cret-password","displayName":"Jane"}'

# Login from a phone, then from a laptop
for device in phone laptop; do
  curl -s -X POST localhost:8081/api/v1/auth/login \
    -H 'Content-Type: application/json' \
    -d "{\"email\":\"jane@example.com\",\"password\":\"s3cret-password\",\"deviceId\":\"$device\"}"
done

# Use the accessToken from the last response
TOKEN=<accessToken>
curl -s localhost:8082/api/v1/me/logins -H "Authorization: Bearer $TOKEN"
curl -s localhost:8082/api/v1/me/devices -H "Authorization: Bearer $TOKEN"
```

The laptop login comes back as `HIGH` risk with reason `NEW_DEVICE`.

Open Jaeger, pick `auth-service` and find the `POST /api/v1/auth/login` trace: it
continues into risk-service through the Kafka message.

## API

### auth-service

| Method | Path                      | Auth   | Description                          |
|--------|---------------------------|--------|--------------------------------------|
| POST   | `/api/v1/auth/register`   | public | Create an account                    |
| POST   | `/api/v1/auth/login`      | public | Returns access and refresh tokens    |
| POST   | `/api/v1/auth/refresh`    | public | Rotates the refresh token            |
| POST   | `/api/v1/auth/logout`     | public | Revokes a refresh token              |
| GET    | `/api/v1/users/me`        | JWT    | Current user profile                 |
| GET    | `/.well-known/jwks.json`  | public | Public signing keys                  |

### risk-service

| Method | Path                      | Auth | Description                             |
|--------|---------------------------|------|-----------------------------------------|
| GET    | `/api/v1/me/logins`       | JWT  | Recent logins with risk level (`limit`) |
| GET    | `/api/v1/me/devices`      | JWT  | Devices seen for the current user       |

Errors follow [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) (`application/problem+json`).

Both services expose `/actuator/health` (with liveness and readiness probes) and
`/actuator/prometheus`.

## Tests

```bash
mvn verify
```

Unit tests cover the login flow and the risk rules. Integration tests start
PostgreSQL, Redis, MongoDB and Kafka with Testcontainers and check the full flows:
register → login → protected resource → token rotation, account lockout, event
publishing, new-device detection and duplicate event handling.

## Roadmap

- Signing key from a Kubernetes Secret, so auth-service can scale out
- Notify the user on `HIGH` risk logins

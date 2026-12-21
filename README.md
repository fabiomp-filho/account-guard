# account-guard

[![CI](https://github.com/fabiomp-filho/account-guard/actions/workflows/ci.yml/badge.svg)](https://github.com/fabiomp-filho/account-guard/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 3.5](https://img.shields.io/badge/Spring%20Boot-3.5-brightgreen)

Distributed authentication with login risk analysis, built with Java 21 and Spring Boot 3.

**auth-service** signs users in and issues JWTs. **risk-service** watches every
successful login through Kafka and flags new devices and IP changes, the way identity
platforms protect accounts from takeover. **device-service** recognises browsers
with a signed cookie and scores each login attempt before the password is checked.
**notification-service** emails sign-in codes and new-device alerts.
There are two public entry points:
**web-bff** for the browser app, which keeps tokens on the server, and
**api-gateway** for API clients such as mobile apps.

![Account activity page](docs/activity.png)

```mermaid
flowchart LR
    browser([Browser<br/>React app])
    api([API client<br/>mobile, scripts])
    subgraph edge [Public]
        B[web-bff<br/>session cookie, CSRF<br/>tokens kept server-side]
        G[api-gateway<br/>JWT check, routing]
    end
    subgraph internal [Internal network]
        subgraph auth-service
            A[REST API] --> PG[(PostgreSQL<br/>users)]
            A --> R[(Redis<br/>refresh tokens<br/>failed attempts)]
        end
        subgraph risk-service
            L[Kafka listener] --> M[(MongoDB<br/>devices<br/>assessments)]
            Q[REST API] --> M
        end
        subgraph device-service
            DV[Identification<br/>and reputation] --> DR[(Redis<br/>devices, counters)]
        end
        N[notification-service] --> MAIL[(SMTP<br/>Mailpit locally)]
        K{{Kafka}}
        S[(Redis<br/>web sessions)]
    end
    browser --> B
    api --> G
    B --> A
    B --> Q
    B --> S
    B --> DV
    G -- /api/v1/auth, /api/v1/users --> A
    G -- /api/v1/me --> Q
    A -- auth.login-succeeded --> K
    K --> L
    L -- risk.login-flagged --> K
    B -- verification code --> K
    K --> N
```

## Stack

| Concern        | Choice                                                         |
|----------------|----------------------------------------------------------------|
| Language       | Java 21 (records, virtual threads)                             |
| Framework      | Spring Boot 3.5, Spring Cloud Gateway (MVC), Spring Security, OAuth2 Resource Server |
| Messaging      | Apache Kafka (KRaft), dead-letter topic                        |
| Storage        | PostgreSQL + Flyway, Redis, MongoDB                            |
| Observability  | Actuator, Micrometer, Prometheus endpoint, OpenTelemetry + Jaeger |
| Tests          | JUnit 5, Mockito, AssertJ, Testcontainers, Awaitility          |
| Web            | React 19, TypeScript, Vite, Ant Design; Spring Session (Redis) in the BFF |
| Delivery       | Docker multi-stage build, Docker Compose, Kubernetes (kustomize), GitHub Actions |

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

- **Tokens never reach the browser.** web-bff signs in on the user's behalf and keeps
  the access and refresh tokens in a Redis-backed session. The browser gets only an
  `HttpOnly`, `SameSite=Strict` session cookie, so an XSS bug cannot steal a token.
  The session id is renewed on sign-in (no session fixation), every state-changing
  request needs a CSRF token sent in a header, and a Content Security Policy only
  allows the app's own scripts.
- **Refresh once, even under parallel requests.** The BFF refreshes the access token
  shortly before it expires. Refresh tokens are single-use, so requests of the same
  session share a lock (striped `ReentrantLock`, which does not pin virtual threads).
- **Devices are recognised by the server, not by the browser.** device-service issues a
  signed device token (`deviceId.issuedAt.keyId.HMAC`) that the BFF keeps in a neutral,
  `HttpOnly` cookie. Only device-service holds the keys, so a device id cannot be
  invented or copied into a valid cookie, and risk-service receives a trustworthy id.
  When the cookie is missing, browser signals help recover the same id: each signal is
  stored only as a hash, compared one by one (a browser update changes one signal, not
  the device), and only against devices seen on the same network. The high-entropy
  canvas signal must match exactly, so similar machines in one office are not merged,
  and a device recovered without its cookie adds risk for a while instead of being
  fully trusted. Signing keys rotate
  through the key id; old tokens are re-signed on the next visit.
- **Pre-login reputation.** Before a password is checked, device-service scores the
  attempt from Redis counters: device age, failures and distinct accounts per device and
  per IP, failures per account (distributed attacks). Emails are counted only as keyed
  hashes. The score maps to a challenge (none, CAPTCHA, step-up) with thresholds that
  move randomly by a few points, so they cannot be found by probing. Only the decision
  leaves the service; score and reasons go to logs and metrics.
- **Invisible CAPTCHA, enforced only when needed.** The web app runs Cloudflare
  Turnstile on every sign-in and always sends its token. The BFF verifies it only when
  device-service asks for a challenge, before the password is checked. A failed
  challenge, a wrong password and an unknown email all get the same `401` body, so a
  client cannot tell which defence stopped it. If device-service is unavailable, every
  attempt is treated as unknown and needs a valid CAPTCHA. Local setups use
  Cloudflare's public test keys; real keys come from `CAPTCHA_SITE_KEY` and
  `CAPTCHA_SECRET_KEY`.
- **A right password is not always enough.** For the riskiest attempts (step-up), the
  BFF checks the password but does not open the session: it emails a 6-digit code and
  keeps the pending sign-in server-side, storing only a salted hash of the code. The code
  expires in 10 minutes and allows 5 tries; then the sign-in is discarded and its tokens
  revoked. This is the only answer that differs, and only after a correct password, so
  it reveals nothing to someone guessing passwords.
- **The owner hears about it.** When risk-service flags a sign-in from a new device, it
  publishes `risk.login-flagged`; notification-service emails the owner. Email delivery
  is retried with backoff and never blocks a sign-in.
- **Edges talk to services directly.** The BFF calls the services over the internal
  network instead of going through the gateway; otherwise every web login would look
  like it came from the BFF's IP. Both edges forward the real client IP themselves.
- **Only the edges are exposed.** api-gateway rejects requests without a valid JWT
  before they reach a service, and the services validate the token again, so a
  request that bypasses the edges inside the network is still checked.
- **The edges decide what clients may send.** The gateway removes `traceparent`,
  `tracestate`, `baggage`, `Forwarded` and `X-Forwarded-*` from every external request.
  Clients cannot pick the trace id or fake their IP address: `X-Forwarded-For` is set
  from the TCP connection only, which matters because risk-service scores logins by IP.

- **Stateless access tokens, stateful refresh tokens.** Access tokens are short-lived
  JWTs signed with RS256. Refresh tokens are opaque, stored in Redis with a TTL and
  **rotated** on every use (`GETDEL`), so a stolen token works at most once.
- **Local token validation.** risk-service validates JWTs with the public key from
  `/.well-known/jwks.json`; it never calls auth-service per request.
- **Brute-force protection without lockout.** Failed logins are counted per email in
  Redis. After a few failures each new attempt for that email is slowed down
  exponentially, with random jitter. Accounts are never locked, so nobody can lock
  someone else out by failing on purpose, and the owner can always sign in.
- **Nothing to learn from the responses.** Wrong password, unknown email and throttled
  attempts get the same `401` body, with no `Retry-After` or attempt counter. Unknown
  emails are checked against a placeholder BCrypt hash so timing does not reveal which
  accounts exist. Registration always answers `202` with no body, even when the email
  is taken (the original account is left untouched).
- **Event contracts, not shared code.** Each service owns its copy of the events it
  publishes or reads. The `contracts/` folder holds one example message per topic: the
  producer tests that it serializes to exactly that shape, and every consumer tests
  that it can read it. Event JSON is fixed explicitly (ISO-8601 dates, no Java type
  headers) instead of relying on library defaults. Consumers ignore unknown fields, so
  producers can add fields freely. Events are keyed by user id to keep per-user ordering.
- **At-least-once and idempotent.** The consumer stores the `eventId` with a unique
  index and skips redelivered events. Failing records are retried 3 times and then
  sent to `auth.login-succeeded.DLT` so a poison message never blocks a partition.
- **Password change and reset end every sign-in.** Rules live in auth-service, which
  owns credentials and refresh tokens; the BFF only exposes the screens and forwards.
  Refresh tokens are indexed per user in Redis, so changing or resetting the password
  (or "sign out everywhere") revokes all of them at once. auth-service then publishes
  `account.sessions-revoked`, and the BFF deletes that user's browser sessions from Redis
  (Spring Session indexed by user id), so other devices are signed out right away instead
  of when their access token expires. Changing the password needs the current one and is
  slowed down like a login. Reset requests always answer `202`, publish without waiting for
  the broker (no timing difference for unknown emails), send at most one link per email per
  minute, and the link is single-use, valid for 30 minutes and stored only as a hash.
- **Pure risk rules.** `RiskPolicy` has no framework code:
  new device → `HIGH`, known device from another IP → `MEDIUM`, otherwise `LOW`.
- **One trace across the Kafka hop.** Micrometer Tracing with the OpenTelemetry bridge
  puts the trace context in a `traceparent` Kafka header, so the HTTP login, the
  published event and its consumption in risk-service show up as a single trace in
  Jaeger. Logs carry the same `traceId` and `spanId`.
  The gateway returns the trace id in an `X-Trace-Id` header on every response,
  including 401 and 403 errors, so a client report can be matched to its trace.
  Only the trace id is exposed; span ids and internal details stay server-side.
- **Virtual threads** are enabled in both services (`spring.threads.virtual.enabled`).

### Known trade-offs

- The login event is published after authentication without a transactional outbox:
  login has no database write to couple it with, and a broker outage must not block
  sign-in. A lost event means one login is not assessed.
- If the `account.sessions-revoked` event is lost, other browsers stay signed in only
  until their access token expires: their next refresh is rejected because the refresh
  tokens were already revoked.
- The RSA signing key is generated at startup to keep local setup at zero steps.
  In production it would come from a secret store, with key rotation through JWKS.

## Running locally

Requirements: Docker. To run outside Docker, Java 21 and Maven.

```bash
docker compose up --build
```

| Service             | URL                    |
|---------------------|------------------------|
| Web app (web-bff)   | http://localhost:8090  |
| API (api-gateway)   | http://localhost:8080  |
| Jaeger UI           | http://localhost:16686 |
| Mailpit (emails)    | http://localhost:8025  |

Open the web app, create an account and sign in. Sign in again from a private window
(a new device for the app): the activity page flags it as high risk and the alert email
shows up in Mailpit. Step-up codes are delivered to Mailpit as well.

### Web app development

```bash
docker compose up --build        # backend
cd frontend && npm install && BFF_URL=http://localhost:8090 npm run dev
```

Vite serves the app on http://localhost:5173 and proxies `/bff` to the BFF, so the
session cookie works the same as in production.

### Kubernetes (kind)

```bash
kind create cluster --name account-guard
docker build --build-arg SERVICE=auth-service -t account-guard/auth-service:latest .
docker build --build-arg SERVICE=risk-service -t account-guard/risk-service:latest .
docker build --build-arg SERVICE=api-gateway -t account-guard/api-gateway:latest .
docker build --build-arg SERVICE=device-service -t account-guard/device-service:latest .
docker build --build-arg SERVICE=notification-service -t account-guard/notification-service:latest .
docker build -f web-bff/Dockerfile -t account-guard/web-bff:latest .
kind load docker-image account-guard/auth-service:latest account-guard/risk-service:latest \
  account-guard/api-gateway:latest account-guard/web-bff:latest account-guard/device-service:latest \
  account-guard/notification-service:latest --name account-guard

kubectl apply -k k8s/
kubectl -n account-guard port-forward svc/api-gateway 8080:8080
kubectl -n account-guard port-forward svc/web-bff 8090:8090
kubectl -n account-guard port-forward svc/jaeger 16686:16686
kubectl -n account-guard port-forward svc/mailpit 8025:8025
```

The manifests in `k8s/` run each service with startup, liveness and readiness probes
and resource limits. risk-service runs 2 replicas that split the topic's partitions
through the consumer group. auth-service stays at 1 replica because its signing key
lives in memory; scaling it needs a shared key from a Secret first. Backing services
are single-node and ephemeral, for local use only.

### Try it

```bash
# Register
curl -s -X POST localhost:8080/api/v1/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"jane@example.com","password":"s3cret-password","displayName":"Jane"}'

# Login from a phone, then from a laptop
for device in phone laptop; do
  curl -s -X POST localhost:8080/api/v1/auth/login \
    -H 'Content-Type: application/json' \
    -d "{\"email\":\"jane@example.com\",\"password\":\"s3cret-password\",\"deviceId\":\"$device\"}"
done

# Use the accessToken from the last response
TOKEN=<accessToken>
curl -s localhost:8080/api/v1/me/logins -H "Authorization: Bearer $TOKEN"
curl -s localhost:8080/api/v1/me/devices -H "Authorization: Bearer $TOKEN"
```

The laptop login comes back as `HIGH` risk with reason `NEW_DEVICE`.

Open Jaeger, pick `auth-service` and find the `POST /api/v1/auth/login` trace: it
continues into risk-service through the Kafka message.

## API

All endpoints are called through the gateway at `http://localhost:8080`.

### auth-service

| Method | Path                      | Auth   | Description                          |
|--------|---------------------------|--------|--------------------------------------|
| POST   | `/api/v1/auth/register`   | public | Create an account (always `202`)     |
| POST   | `/api/v1/auth/login`      | public | Returns access and refresh tokens    |
| POST   | `/api/v1/auth/refresh`    | public | Rotates the refresh token            |
| POST   | `/api/v1/auth/logout`     | public | Revokes a refresh token              |
| POST   | `/api/v1/auth/password-resets` | public | Emails a reset link (always `202`) |
| POST   | `/api/v1/auth/password-resets/confirm` | public | Sets a new password with the link's token |
| POST   | `/api/v1/account/password` | JWT   | Changes the password (needs the current one) |
| POST   | `/api/v1/account/sign-out-everywhere` | JWT | Revokes every refresh token of the user |
| GET    | `/api/v1/users/me`        | JWT    | Current user profile                 |
| GET    | `/.well-known/jwks.json`  | internal | Public signing keys (not routed by the gateway) |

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

Unit tests cover the pure rules (risk policy, reputation score, fingerprint similarity,
token signing and key rotation, throttle delays) and the login flow with mocks.
Integration tests run against real PostgreSQL, Redis, MongoDB and Kafka with
Testcontainers:

| Module | What is proven |
|--------|----------------|
| auth-service | register, login, protected resource, refresh token rotation; no lockout after repeated failures but the slowdown is applied; identical answers for unknown and known emails; taken emails look like new ones; login events carry the trace context; password change and reset revoke every refresh token, a reset link works once, reset requests look the same for unknown emails |
| risk-service | new device flagged as high risk and published to `risk.login-flagged`; redelivered events processed once |
| device-service | scenarios with test users: Alice keeps her device across networks and after clearing cookies; Bob, on the same laptop model in her office, is not merged with her; Mallory trying many accounts ends in step-up and cannot forge device ids; a distributed attack on Carol from fresh devices still raises a CAPTCHA; cookies signed with the previous key are re-signed; counters never store emails |
| web-bff | over real HTTP with sessions in real Redis: cookie attributes, step-up sign-in surviving the round trip through Redis, session removed on sign-out, ending one user's sessions leaves other users signed in. Against a mock backend: tokens never in responses, CSRF enforcement, single refresh of an expiring token, CAPTCHA verified only when challenged and failing exactly like a wrong password, wrong codes discarding the pending sign-in, password change forwarding the access token and ending the session |
| api-gateway | routing, JWT rejection, trace propagation, forged `traceparent` and `X-Forwarded-For` dropped |
| notification-service | Kafka events become emails, including the reset link |

Event contracts in `contracts/` are checked on both sides of every topic (see
[contracts/README.md](contracts/README.md)).

## Roadmap

- Signing key from a Kubernetes Secret, so auth-service can scale out
- Device attestation for mobile clients (Play Integrity, App Attest) behind api-gateway

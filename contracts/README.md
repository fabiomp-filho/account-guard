# Event contracts

One example message per Kafka topic. Services do not share event classes; instead,
the producer and every consumer of a topic test against the file here:

- the producer checks that its event serializes to exactly this shape (no missing or extra fields);
- each consumer checks that it can read this message with its own deserializer.

Changing a file here is a contract change: both sides' tests must pass again.

| File | Producer | Consumers |
|------|----------|-----------|
| `auth.login-succeeded.json` | auth-service | risk-service |
| `risk.login-flagged.json` | risk-service | notification-service |
| `notification.verification-code-requested.json` | web-bff | notification-service |
| `account.password-changed.json` | auth-service | notification-service |
| `account.sessions-revoked.json` | auth-service | web-bff |
| `account.password-reset-requested.json` | auth-service | notification-service |

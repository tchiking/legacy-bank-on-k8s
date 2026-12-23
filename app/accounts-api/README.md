# accounts-api

Jakarta EE 10 REST API for WildFly: reads accounts, moves money between them, and publishes
each committed transfer to the Kafka topic `transfers`.

## Build

```sh
mvn package        # Java 17+; runs the unit tests, writes target/accounts-api.war
```

## What the server must provide

| Need | Details |
|---|---|
| WildFly with Jakarta EE 10 or later | The WAR bundles only `kafka-clients`; everything else comes from WildFly. |
| Datasource `java:jboss/datasources/BankDS` | PostgreSQL, with the PostgreSQL JDBC driver installed in WildFly. |
| Tables | Run `db/schema.sql` once (creates `accounts`, `transfers`, and two sample accounts). The app never creates or changes tables. |
| `KAFKA_BOOTSTRAP` env var | e.g. `kafka:9092`. If it is missing, the deployment fails on purpose. |
| Topic `transfers` | Create it up front, unless the broker auto-creates topics. |

## API

WildFly serves a WAR under its file name, so every path starts with `/accounts-api`:

```sh
curl localhost:8080/accounts-api/health                  # {"status":"UP"}
curl localhost:8080/accounts-api/accounts/1              # {"balance":1000.00,"id":1,"owner":"alice"}
curl -X POST localhost:8080/accounts-api/transfers \
     -H 'Content-Type: application/json' \
     -d '{"from": 1, "to": 2, "amount": 25.00}'
```

`POST /transfers` answers:

- `201` with the transfer
- `400` bad input: missing field, same account twice, amount ≤ 0, or more than 2 decimals
- `404` unknown account
- `409` insufficient funds

`/health` checks no dependency, so it stays `UP` when PostgreSQL or Kafka is down.

## Transfer events

After the transaction commits, one message goes to `transfers`. Its key is the transfer id:

```json
{"transferId":42,"from":1,"to":2,"amount":25.00,"createdAt":"2026-12-20T10:15:30.123456Z"}
```

A transfer that rolls back publishes nothing. Publishing is best effort: if Kafka can't take the
message (unreachable for more than 5 s, or delivery fails), the transfer stays committed and the
app logs `SEVERE transfer event not delivered/sent: <json>`. The event is not retried.

So a Kafka outage loses events: a good thing to try in a chaos test. The usual fix is an outbox:
write the event to a table in the same transaction as the transfer, and have a separate process
send that table's rows to Kafka.

## Not tested yet

The unit tests pass, but the app has never run on a real WildFly with PostgreSQL and Kafka.
On the first deploy, check:

- With `KAFKA_BOOTSTRAP` unset, the deployment fails with
  `environment variable KAFKA_BOOTSTRAP is not set`.
- `db/schema.sql` runs on PostgreSQL without errors. It has not been run there yet.
- The `POST /transfers` curl above answers `201`. WildFly's JSON-B reads the request body into a
  Java record, and that part is untested.

# Load test

Measures `POST /orders` throughput and latency, and lets you compare **platform threads vs virtual
threads** (ADR 0005). Uses [k6](https://k6.io).

## Run

```bash
# 1. Start the stack (gateway stub approves payments)
docker compose up -d --build

# 2. Platform threads (default)
k6 run load/order-load.js

# 3. Virtual threads — restart the service with the `vt` profile, then re-run
SPRING_PROFILES_ACTIVE=vt docker compose up -d order-service
k6 run load/order-load.js
```

Point at another host with `-e BASE_URL=http://host:8080`.

## What to record

For each configuration, capture from the k6 summary and from `/actuator/prometheus`:

| Metric | Source |
|---|---|
| Requests/s, iterations/s | k6 `http_reqs`, `iterations` |
| Latency p95 / p99 | k6 `http_req_duration` |
| Error rate | k6 `http_req_failed` |
| Outbox backlog under load | `orders_outbox_pending` |
| DB pool saturation | `hikaricp_connections_*` |
| CPU / memory | `docker stats` |

Then fill in the results table in the project README (problem → decisions → **results**). The point
is honest, measured numbers — not an assumed winner. Tune `maximum-pool-size` and consumer
concurrency against what the measurements show (see ADR 0005).

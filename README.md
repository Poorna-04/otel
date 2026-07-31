# OTel Pure

OpenTelemetry observability demo using **Quarkus**, **Prometheus**, **Grafana**, and **Jaeger** — no Micrometer.

## Stack

| Component | Version |
|---|---|
| Quarkus | 3.15.3 |
| OTel Collector | 0.99.0 |
| Prometheus | 2.51.2 |
| Grafana | 10.4.2 |
| Jaeger | 1.56 |

## Run

```bash
# Start observability stack
docker compose up -d

# Start app
cd app && mvn quarkus:dev

# Generate traffic
chmod +x test.sh && ./test.sh
```

## URLs

| Service | URL | Login |
|---|---|---|
| App | http://localhost:8080 | — |
| Grafana | http://localhost:3000 | admin / admin |
| Prometheus | http://localhost:9090 | — |
| Jaeger | http://localhost:16686 | — |

## Endpoints

| | Path | Description |
|---|---|---|
| GET | `/hello` | Increments request counter |
| POST | `/order` | Simulates order with DB + payment spans |
| GET | `/fail` | Always 500 — increments error counter |
| GET | `/users/join` | Increments active-users gauge |
| GET | `/users/leave` | Decrements active-users gauge |

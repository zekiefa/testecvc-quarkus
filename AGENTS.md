# AGENTS.md — Reservations API (testecvc-quarkus)

## What this project is

A **Quarkus** REST API that sells and manages hotel reservations in a **B2B bedbank** model
(ADR-005): agencies allocate inventory via hold/confirm, the service persists the booking in its
own domain (price, 11.76% commission, status) and bills monthly.

Two contracts: **v2** (public, `X-Api-Key`, served from `openapi/service-v2.yaml`) and
**v1** (discontinued, removed from the code). The broker is a separate repository
(`testecvc-broker-quarkus`), on port 8081.

## Stack

Java 25 · Quarkus 4.0.1 · Maven 3.10 · PostgreSQL 16 · Flyway · Panache · Jackson 3.

## Commands

```bash
# Build (no tests)
mvn clean package -DskipTests

# Tests + coverage (requires Docker and ports 8080/8081 FREE)
mvn verify

# Single test
mvn test -Dtest=ClassName

# Dev (Postgres via Dev Services)
mvn quarkus:dev -DdebugHost=0.0.0.0
```

> **Free the ports before `mvn verify`.** `WireMockExtensions` starts WireMock on a fixed port;
> with the API/broker running in the background the build fails with `Failed to bind to 0.0.0.0:8080`.

If the JDK is not the environment's 25: `JAVA_HOME=.../jdk25 PATH=$JAVA_HOME/bin:$PATH mvn ...`
(this checkout uses local `.tools/jdk25` and `.m2repo`).

## Conventions

- **Contract-first:** `/q/openapi` serves `openapi/service-v2.yaml` (scanning disabled). When you
  change an endpoint, schema or status, **update the YAML** — `OpenApiContractTest` fails if a route disappears.
- **Constructor, not field `@Inject`** (Sonar: field injection). Dependencies come in through the constructor.
- **Errors are always `application/problem+json`** (RFC 7807) with `type`, `status`, `detail` and `traceId`.
  Never return a raw 500.
- **Multi-tenant via `X-Api-Key`**: `TenantAuthFilter` populates `TenantContext`; the resource reads
  from there, never from a query param. One client never sees another client's data (404, not 403).
- **Idempotency:** same owner's key → replay; another owner's key → 409.
- **Jackson 3** rejects `null` for a primitive — an incomplete payload fails instead of becoming `0`.
- Booking states are a graph (`BookingStatus.allowedTransitions`), not `if`s. Invalid transition → 409.

## Structure

```
src/main/java/br/com/cvc/evaluation/
  agency/      tenant, API key, invoices
  booking/     booking, repository, creation (price + commission), cancellation
  broker/      broker v1/v2 client and failure translation
  catalog/     catalog, quoting, freshness
  inventory/   own inventory and reconciliation
  endpoint/    REST resources (v2)
  web/         filters (API key, rate limit, traceId), context
openapi/service-v2.yaml   public contract
```

## Quality

- `jacoco:check` runs in `mvn verify` (BUNDLE 0.7). A PR is only "ready" with green checks.
- When you change covered logic, run mutation testing if configured (`-Pmutation`).
- PR: build + tests + Sonar + CodeQL green before calling it ready.

## General Rules

### Commit conventions

`type: imperative sentence` (e.g. `fix: confirm hold and persist the booking`).
The body explains the **why** and the observable effect.

### Context7 MCP

Always use Context7 MCP when I need library/API documentation, code generation, setup or
configuration steps without me having to explicitly ask.

---

## Skills in this repository

Process knowledge lives in skills, not in this file:

| Skill | When to load |
|---|---|
| `.agents/skills/issue-tracker` | before deciding whether something becomes a task, who may close it, and how a session ends |
| `.agents/skills/beads-task-system` | for the `bd` commands (`prime`, `ready`, `create`, `claim`, `close`, dependencies) |

Rule of thumb: **policy** → `issue-tracker`; **command** → `beads-task-system`.
This `AGENTS.md` covers what belongs to the project (build, tests, code conventions).

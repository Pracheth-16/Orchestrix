# Smart Task Orchestration Platform

A microservices backend where users define workflows as a DAG of interdependent
tasks, submit them, and the system executes tasks automatically in dependency
order using event-driven, asynchronous processing over RabbitMQ.

## Services

| Service                 | Port | Responsibility |
|-------------------------|------|-----------------|
| `auth-service`          | 8081 | Register/login, issues JWTs, `/api/auth/validate` introspection |
| `workflow-service`      | 8082 | Workflow/task CRUD, cycle detection, dependency-resolution loop |
| `task-execution-service`| 8083 | Consumes `TaskReadyEvent`, executes tasks, retry/backoff/DLQ, idempotency |
| `notification-service`  | 8084 | Consumes workflow/task outcome events, sends (log-stubbed) notifications |

Shared code (JWT filter/provider, event DTOs, RabbitMQ topology) lives in the
`common` module and is a compile dependency of every service.

## Tech stack

Java 17, Spring Boot 3.2, Spring Web, Spring Data JPA, Spring Security, JWT
(jjwt), RabbitMQ (Spring AMQP), PostgreSQL (H2 driver also on the classpath
for quick local experiments), Resilience4j (circuit breaker), Maven multi-module
build, JUnit 5 + Mockito, Docker / docker-compose.

## Running it

Prerequisites: Docker + Docker Compose. That's it -- Maven/Java aren't needed
on the host; each service is built inside its own multi-stage Dockerfile.

```bash
docker-compose up --build
```

This starts, in order: Postgres, RabbitMQ, then all four services once their
dependencies report healthy. First build takes a few minutes (each service
compiles the `common` module fresh inside its own image layer). Once up:

- auth-service:           http://localhost:8081
- workflow-service:        http://localhost:8082
- task-execution-service:  http://localhost:8083
- notification-service:    http://localhost:8084
- RabbitMQ management UI:  http://localhost:15672 (guest/guest)

Tear down with `docker-compose down -v` (the `-v` also drops the Postgres volume).

To run a single service against Docker-provided Postgres/RabbitMQ without
rebuilding images, e.g. for local debugging:

```bash
docker-compose up -d postgres rabbitmq
cd workflow-service && mvn spring-boot:run
```

## Running the tests

```bash
mvn -T1C test
```

Covers: DAG cycle detection (`workflow-service/.../dag/DagUtilCycleDetectionTest`),
the dependency-resolution loop -- given a DAG and a set of completed tasks,
correctly identifying newly-unblocked tasks
(`workflow-service/.../dag/DagUtilDependencyResolutionTest`), JWT
issuance/validation (`common/.../security/JwtTokenProviderTest`), the
idempotency + retry/backoff/DLQ loop
(`task-execution-service/.../messaging/TaskReadyEventListenerTest`), and the
notification listener's event routing.

## Authentication

Every synchronous REST call (not the async events) must carry:

```
Authorization: Bearer <token>
```

`auth-service` issues HS256 JWTs containing the user id (`uid` claim), the
username (`sub`), and roles (`roles` claim), signed with a secret shared by
every service (`JWT_SECRET` env var / `jwt.secret` property -- **must be
identical across services** or verification fails). Each service wires the
same `JwtAuthenticationFilter` (from `common`) into its Spring Security
filter chain, so tokens are verified **locally** by signature -- no network
round-trip to auth-service is required on the hot path. `auth-service` also
exposes `POST /api/auth/validate?token=...` as a public introspection
endpoint for cases where a live check is preferred.

## API contract

### Register

```
POST http://localhost:8081/api/auth/register
Content-Type: application/json

{ "username": "kashyap", "password": "hunter2-password" }

201 Created
{ "token": "eyJ...", "tokenType": "Bearer", "userId": 1, "username": "kashyap", "roles": ["USER"] }
```

### Login

```
POST http://localhost:8081/api/auth/login
Content-Type: application/json

{ "username": "kashyap", "password": "hunter2-password" }

200 OK
{ "token": "eyJ...", "tokenType": "Bearer", "userId": 1, "username": "kashyap", "roles": ["USER"] }
```

### Create a workflow

Tasks reference each other by a request-scoped `key` (not a database id,
since ids don't exist until the workflow is persisted). The graph is
validated for cycles at creation time (DFS visiting/visited coloring); a
cyclic graph returns `400 CYCLE_DETECTED`.

```
POST http://localhost:8082/api/workflows
Authorization: Bearer <token>
Content-Type: application/json

{
  "name": "New Employee Onboarding",
  "description": "Provision accounts and send welcome materials",
  "tasks": [
    { "key": "create-account",   "name": "Create user account",        "dependsOn": [] },
    { "key": "provision-email",  "name": "Provision email mailbox",    "dependsOn": ["create-account"] },
    { "key": "provision-vpn",    "name": "Provision VPN access",       "dependsOn": ["create-account"] },
    { "key": "send-welcome",     "name": "Send welcome email",         "dependsOn": ["provision-email", "provision-vpn"] },
    { "key": "notify-manager",   "name": "Notify manager fail-demo",   "dependsOn": ["send-welcome"] }
  ]
}

201 Created
{ "id": 1, "name": "New Employee Onboarding", "status": "DRAFT", "tasks": [ ... ] }
```

(The last task's name deliberately contains "fail" -- `SimulatedTaskExecutor`
treats any task whose name contains "fail" as deterministically failing, so
you can watch the retry/backoff/DLQ/`WorkflowFailedEvent` path end to end.
Drop it, or rename it, for an all-success run.)

### Submit the workflow

Computes the initial ready set (tasks with zero dependencies -- here just
`create-account`), marks them `READY`, and publishes a `TaskReadyEvent` for
each.

```
POST http://localhost:8082/api/workflows/1/submit
Authorization: Bearer <token>

200 OK
{ "id": 1, "status": "RUNNING", "correlationId": "9c3e...-...", "tasks": [ ... ] }
```

### Check status

```
GET http://localhost:8082/api/workflows/1
Authorization: Bearer <token>
```

```
GET http://localhost:8082/api/workflows        # list workflows owned by the caller
Authorization: Bearer <token>
```

## curl walkthrough (register -> login -> create -> submit -> observe)

```bash
# 1. Register
curl -s -X POST http://localhost:8081/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"kashyap","password":"hunter2-password"}' | tee /tmp/register.json

TOKEN=$(python3 -c "import json;print(json.load(open('/tmp/register.json'))['token'])")

# 2. (or login, if already registered)
curl -s -X POST http://localhost:8081/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"kashyap","password":"hunter2-password"}'

# 3. Create a workflow with 5 tasks (diamond dependency + one deliberately-failing leaf)
curl -s -X POST http://localhost:8082/api/workflows \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{
    "name": "New Employee Onboarding",
    "tasks": [
      {"key":"create-account","name":"Create user account","dependsOn":[]},
      {"key":"provision-email","name":"Provision email mailbox","dependsOn":["create-account"]},
      {"key":"provision-vpn","name":"Provision VPN access","dependsOn":["create-account"]},
      {"key":"send-welcome","name":"Send welcome email","dependsOn":["provision-email","provision-vpn"]},
      {"key":"archive-ticket","name":"Archive onboarding ticket","dependsOn":["send-welcome"]}
    ]
  }' | tee /tmp/workflow.json

WORKFLOW_ID=$(python3 -c "import json;print(json.load(open('/tmp/workflow.json'))['id'])")

# 4. Submit -> kicks off the async pipeline
curl -s -X POST http://localhost:8082/api/workflows/$WORKFLOW_ID/submit \
  -H "Authorization: Bearer $TOKEN"

# 5. Poll status
watch -n1 "curl -s http://localhost:8082/api/workflows/$WORKFLOW_ID -H 'Authorization: Bearer $TOKEN' | python3 -m json.tool"

# 6. Watch task execution order across services
docker-compose logs -f workflow-service task-execution-service notification-service
```

Every log line across all four services is tagged
`[correlationId=<uuid>]` for the run, so `docker-compose logs | grep <uuid>`
traces one workflow execution end to end.

A `POST /api/auth/validate?token=<token>` call, and a rejected cyclic
workflow (`400 CYCLE_DETECTED`), are also worth trying:

```bash
curl -s -X POST "http://localhost:8081/api/auth/validate?token=$TOKEN"

curl -s -X POST http://localhost:8082/api/workflows \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"Bad Graph","tasks":[
    {"key":"a","name":"A","dependsOn":["b"]},
    {"key":"b","name":"B","dependsOn":["a"]}
  ]}'
# -> 400 { "code": "CYCLE_DETECTED", ... }
```

## Event flow

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Auth as auth-service
    participant WF as workflow-service
    participant MQ as RabbitMQ
    participant TX as task-execution-service
    participant Notif as notification-service

    User->>Auth: POST /api/auth/login
    Auth-->>User: JWT

    User->>WF: POST /api/workflows (DAG)
    WF->>WF: DFS cycle detection
    WF-->>User: 201 Created (DRAFT)

    User->>WF: POST /api/workflows/{id}/submit
    WF->>WF: computeInitialReadyTasks() (Kahn's-style, in-degree 0)
    WF->>MQ: TaskReadyEvent(task A) [task.ready]
    WF-->>User: 200 OK (RUNNING)

    MQ->>TX: TaskReadyEvent(task A)
    TX->>TX: idempotency claim (idempotencyKey)
    TX->>TX: execute() -- delay + mock HTTP call (circuit breaker)
    alt success
        TX->>MQ: TaskCompletedEvent(task A) [task.completed]
    else failure (retryable)
        TX->>MQ: TaskFailedEvent(retryCount, finalFailure=false)
        TX->>TX: sleep(backoff), retry
    else retries exhausted
        TX->>MQ: TaskFailedEvent(finalFailure=true)
        TX->>MQ: original event -> DLQ
    end

    MQ->>WF: TaskCompletedEvent(task A)
    WF->>WF: mark A COMPLETED
    WF->>WF: computeNewlyUnblockedTasks() -> {B, C}
    WF->>MQ: TaskReadyEvent(task B), TaskReadyEvent(task C)

    MQ->>TX: TaskReadyEvent(task B) / (task C)
    TX->>MQ: TaskCompletedEvent(task B) / (task C)

    MQ->>WF: TaskCompletedEvent(task B)
    MQ->>WF: TaskCompletedEvent(task C)
    WF->>WF: newly unblocked -> {D} (fan-in: needs BOTH B and C)
    WF->>MQ: TaskReadyEvent(task D)

    MQ->>TX: TaskReadyEvent(task D)
    TX->>MQ: TaskCompletedEvent(task D)

    MQ->>WF: TaskCompletedEvent(task D)
    WF->>WF: isWorkflowComplete() == true
    WF->>MQ: WorkflowCompletedEvent [workflow.completed]

    MQ->>Notif: WorkflowCompletedEvent
    Notif->>Notif: log-based notification "send"
```

## Design notes

**Cycle detection.** `workflow-service`'s `DagUtil.validateNoCycles` runs
classic DFS with a WHITE/GRAY/BLACK coloring scheme: GRAY means "on the
current recursion stack"; hitting a GRAY node again is a back-edge, i.e. a
cycle (this also catches a task depending on itself). Run at workflow
creation time, before anything is persisted with real dependency ids.

**Dependency resolution.** `DagUtil.computeNewlyUnblockedTasks(dependencies,
completedTaskIds, alreadyReadyOrCompletedTaskIds)` is the pure function at
the center of the whole system: called once at submission
(`computeInitialReadyTasks`, i.e. in-degree 0) and once per
`TaskCompletedEvent` thereafter. A task is newly unblocked when every id in
its `dependsOn` set is now in `completedTaskIds` and it hasn't already been
made ready -- this correctly handles fan-in (a task with three dependencies
doesn't unblock until all three are done) and diamond graphs.

**Idempotency.** Each `TaskReadyEvent` carries an `idempotencyKey`
(`workflowId:taskId:attempt`). `task-execution-service`'s `IdempotencyGuard`
tries to `INSERT` a row keyed by it, in its own `REQUIRES_NEW` transaction,
before doing any work; a duplicate delivery (broker redelivery after a
crash, or a duplicate publish) hits a primary-key violation and is skipped.

**Retry / backoff / DLQ.** On failure, `TaskReadyEventListener` retries
in-process with exponential backoff (`execution.retry.*` properties: default
3 retries, 1s initial backoff, x2 multiplier) and publishes an intermediate
`TaskFailedEvent(finalFailure=false)` per attempt. Once retries are
exhausted it publishes `TaskFailedEvent(finalFailure=true)`, marks the
idempotency record `FAILED`, and forwards the original event to
`task.ready.dlq` for inspection -- `workflow-service` then fails the whole
workflow and publishes `WorkflowFailedEvent`.

**Circuit breaker.** `SimulatedTaskExecutor`'s mock HTTP call
(`GET /internal/mock-external-call`, standing in for a real downstream
dependency) is wrapped with `@CircuitBreaker(name = "mockExternalService")`
(Resilience4j). If that call starts failing repeatedly the circuit opens and
short-circuits further calls immediately (via the fallback method) instead
of piling up latency/timeouts on every task -- configured in each service's
`application.yml` under `resilience4j.circuitbreaker.instances`.

**Correlation id / tracing.** Every event DTO carries a `correlationId`
(assigned once, at submission). Every listener puts it into SLF4J's MDC
before processing (`CorrelationIdUtil`), and the log pattern in every
service's `application.yml` includes `[correlationId=%X{correlationId}]`, so
`docker-compose logs | grep <correlationId>` traces one workflow run across
all four services. The same mechanism also propagates an inbound
`X-Correlation-Id` header on synchronous REST calls.

## Repository layout

```
smart-task-orchestrator/
  pom.xml                     parent (Maven reactor)
  common/                     JWT filter/provider, event DTOs, RabbitMQ topology
  auth-service/
  workflow-service/
  task-execution-service/
  notification-service/
  docker-compose.yml
```

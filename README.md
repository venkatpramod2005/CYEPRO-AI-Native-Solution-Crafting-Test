# Notification Prioritization Engine

A production-style prototype that decides for each incoming notification event whether to **send immediately (NOW)**, **defer/schedule (LATER)**, or **suppress (NEVER)**. The system is scalable, low-latency, explainable, and fault-tolerant.

---

## Architecture Overview

```
┌──────────────────────────────────────────────────────────────────────┐
│                        CLIENT / API CONSUMER                        │
│                     POST /events  GET /metrics ...                  │
└──────────────────────────────┬───────────────────────────────────────┘
                               │
                               ▼
┌──────────────────────────────────────────────────────────────────────┐
│                   JAVA SPRING BOOT (port 8080)                      │
│                                                                      │
│  ┌────────────┐  ┌──────────────┐  ┌───────────────┐               │
│  │   Event     │  │  Decision    │  │   Rules       │               │
│  │ Controller  │──│  Engine      │──│   Engine      │               │
│  └────────────┘  └──────┬───────┘  └───────────────┘               │
│                         │                                            │
│         ┌───────────────┼───────────────┐                           │
│         ▼               ▼               ▼                           │
│  ┌─────────────┐ ┌─────────────┐ ┌─────────────┐                   │
│  │  Duplicate   │ │   Alert     │ │    Defer    │                   │
│  │  Detection   │ │  Fatigue    │ │  Scheduler  │                   │
│  └──────┬──────┘ └──────┬──────┘ └─────────────┘                   │
│         │               │                                            │
│         │        ┌──────┴──────┐                                    │
│         │        │ In-Memory   │  (Redis Mock)                      │
│         │        │ User Store  │                                    │
│         │        └─────────────┘                                    │
│         │                                                            │
│  ┌──────┴──────────────────────┐  ┌─────────────────┐              │
│  │     H2 Database (JPA)       │  │  Audit Service  │              │
│  │  Events | Rules | Audit     │  │  Metrics Svc    │              │
│  │  Suppressions | Defers      │  └─────────────────┘              │
│  └─────────────────────────────┘                                    │
│                                                                      │
│  ┌─────────────────────────────┐                                    │
│  │  Python AI Client           │──── HTTP ────┐                     │
│  │  + Fallback Scoring         │              │                     │
│  └─────────────────────────────┘              │                     │
└───────────────────────────────────────────────┼─────────────────────┘
                                                │
                                                ▼
┌──────────────────────────────────────────────────────────────────────┐
│                   PYTHON FASTAPI (port 8000)                        │
│                                                                      │
│  ┌────────────────┐  ┌─────────────────────┐                       │
│  │  POST /score    │  │  POST /similarity   │                       │
│  │  Priority ML    │  │  Text Similarity    │                       │
│  │  (heuristic)    │  │  (n-gram Jaccard)   │                       │
│  └────────────────┘  └─────────────────────┘                       │
│                                                                      │
│  ┌────────────────┐                                                 │
│  │  GET /health    │                                                │
│  └────────────────┘                                                 │
└──────────────────────────────────────────────────────────────────────┘
```

---

## Problem Overview

Modern applications bombard users with notifications. Without prioritization, users experience **alert fatigue** — critical alerts get buried under promotional noise, duplicates pile up, and user engagement drops.

This engine solves the problem by applying a multi-stage decision pipeline to every incoming notification:

1. **Expired?** → Suppress immediately
2. **Exact duplicate?** → Suppress (via dedupe key or content hash)
3. **Near-duplicate?** → Suppress (via ML similarity scoring)
4. **Alert fatigue?** → Defer or suppress based on per-user rate limits
5. **Rule overrides?** → Human-configurable rules can force decisions
6. **Priority scoring** → ML + hint + rules → final score determines NOW/LATER/NEVER

---

## Round 1 Deliverables Mapping

This section maps the assignment requirements to concrete parts of the solution:

- **High-level architecture** → Architecture diagram and description in *Architecture Overview*.
- **Decision logic design** → Step-by-step flow in *Decision Logic* and implementation in `DecisionEngine`.
- **Minimal data model** → Entities described in *Data Model* and implemented under `model/` (`Event`, `UserHistory`, `Rule`, `DeferRecord`, `SuppressionRecord`, `AuditLog`).
- **APIs / service interfaces (3–5 endpoints)** → Listed in *API Endpoints* and implemented under `controller/` (Java) and FastAPI routes in `ai-service/main.py`.
- **Duplicate prevention (exact & near-duplicate)** → Strategy in *Duplicate Prevention Strategy*, implemented by `DuplicateDetectionService` (dedupe key + SHA-256 hash) and Python `/similarity` endpoint.
- **Alert fatigue strategy** → Described in *Alert Fatigue Mitigation*, implemented in `AlertFatigueService` with `UserHistory` as an in-memory (Redis-like) store.
- **Fallback strategy for AI/service failures** → Explained in *Fallback Mechanism*, implemented via `PythonAIClient` timeouts and `FallbackScoringService`.
- **Metrics & monitoring plan** → `/metrics` API and `MetricsService`, plus `/ai-metrics` in the Python service and persistent `AuditLog` entries.

This is intended as the walk-through anchor for the round-1 solution review and video.

---

## Decision Logic

```
Event Ingested
  │
  ├─ expires_at < now? ──────────────────── YES ──→ NEVER (expired)
  │
  ├─ Exact duplicate (dedupe_key/hash)? ─── YES ──→ NEVER (duplicate)
  │
  ├─ Near-duplicate (similarity ≥ 0.85)? ── YES ──→ NEVER (near-dup)
  │
  ├─ Priority Score = ML score (or fallback)
  │   + priority_hint adjustment
  │   + rules engine adjustment
  │
  ├─ Rules override? ───────────────────── YES ──→ FORCE decision
  │
  ├─ Alert fatigue triggered? ──────────── YES ──→ LATER (if high score)
  │                                               → NEVER (if low score)
  │
  └─ Final score:
      ≥ 0.6  ──→ NOW
      ≥ 0.3  ──→ LATER
      < 0.3  ──→ NEVER
```

---

## Duplicate Prevention Strategy

### Exact Duplicates
- **Dedupe key**: If `dedupe_key` is provided and matches a previously processed event → NEVER
- **Content hash**: SHA-256 hash of `message + source`. If hash matches → NEVER

### Near-Duplicates
- Calls Python `/similarity` endpoint comparing the new message against the user's last 10 messages
- Uses combined Jaccard (token + character trigram) similarity
- Threshold: **0.85** (configurable in `application.yml`)
- If Python service is unavailable, near-duplicate check is skipped (fails open)

---

## Alert Fatigue Mitigation

| Check | Default | Behavior |
|-------|---------|----------|
| Max notifications/hour | 20 | Excess → LATER or NEVER |
| Cooldown window | 60s | Too soon after last → LATER |
| Channel cap/hour | 10 per channel | Excess on channel → LATER |
| Promotional noise | 50% of hourly cap | Promotions suppressed early |
| Critical bypass | Enabled | Critical events skip all checks |

All counters are **in-memory** (Redis mock via `ConcurrentHashMap`). Per-user windows reset every hour.

---

## Fallback Mechanism

When the Python AI service is unavailable:

1. **Priority scoring** falls back to `FallbackScoringService` — a rule-based heuristic using event type keywords, priority hint, and channel urgency
2. **Near-duplicate detection** is skipped (fails open — no false suppressions)
3. `fallback_used = true` is recorded in the audit log
4. **Critical alerts are never dropped** — they bypass all checks regardless of service availability

---

## Data Model

| Entity | Description |
|--------|-------------|
| `Event` | Incoming notification with all fields + computed decision |
| `UserHistory` | In-memory per-user counters for fatigue tracking |
| `Rule` | Dynamic human-configurable decision rule |
| `DeferRecord` | Deferred notification scheduled for re-evaluation |
| `SuppressionRecord` | Record of suppressed notification with reason |
| `AuditLog` | Full audit trail with decision, explanation, timing |

---

## API Endpoints

### Java Service (port 8080)

| Method | Endpoint | Description |
|--------|----------|-------------|
| `POST` | `/events` | Ingest event, return decision (NOW/LATER/NEVER) |
| `GET` | `/decision/{eventId}` | Retrieve decision for a processed event |
| `POST` | `/rules/update` | Create or update a decision rule |
| `GET` | `/rules` | List all configured rules |
| `GET` | `/audit/{eventId}` | Get audit trail for an event |
| `GET` | `/metrics` | Operational metrics dashboard |

### Python AI Service (port 8000)

| Method | Endpoint | Description |
|--------|----------|-------------|
| `POST` | `/score` | ML priority scoring (0–1) |
| `POST` | `/similarity` | Text similarity detection (0–1) |
| `GET` | `/health` | Health check |
| `GET` | `/ai-metrics` | AI service internal metrics |

---

## What You Need to Download

Before running this project, install the following tools:

### 1. Java Development Kit (JDK) 17 or higher
- **Download:** https://adoptium.net/temurin/releases/?version=17  
  *(Choose "Temurin 17 LTS" — recommended. Select your OS and architecture.)*
- **Verify install:** `java -version` → should print `17` or higher
- **Important:** Set the `JAVA_HOME` environment variable to your JDK install directory

### 2. Apache Maven 3.8 or higher
- **Download:** https://maven.apache.org/download.cgi  
  *(Download the binary zip, extract it, and add `bin/` to your PATH)*
- **Verify install:** `mvn -version` → should print `3.8.x` or higher
- **Alternative:** If you use IntelliJ IDEA, Maven is bundled — no separate install needed

### 3. Python 3.10 or higher
- **Download:** https://www.python.org/downloads/  
  *(Choose Python 3.10, 3.11, or 3.12 — any of these work)*
- **Windows users:** Check **"Add Python to PATH"** during installation
- **Verify install:** `python --version` → should print `3.10.x` or higher

### 4. pip (Python package manager)
- pip is included automatically with Python 3.10+
- **Verify install:** `pip --version`

> **No Docker, Redis, or external database required.** The project uses an in-memory H2 database and a Redis mock — everything runs locally with no extra infrastructure.

---

## How to Run

### 1. Clone or Download the Project

```bash
git clone <repo-url>
cd cypero-notifiation-egine
```

Or download and extract the ZIP from the repository page.

### 2. Start the Python AI Service

```bash
cd ai-service
pip install -r requirements.txt
python main.py
```

The AI service starts on **http://localhost:8000**.

### 3. Start the Java Spring Boot Service

Open a **new terminal**, then:

```bash
cd notification-engine
mvn clean install -DskipTests
mvn spring-boot:run
```

The main service starts on **http://localhost:8080**.

> **Note:** The Java service works without the Python service (uses fallback scoring).  
> Start the Python service first for full ML-based scoring.

### H2 Console
Access the in-memory database at **http://localhost:8080/h2-console**  
JDBC URL: `jdbc:h2:mem:notificationdb` | User: `sa` | Password: *(leave blank)*

---

## Quick Verification

After both services are running, test them:

```bash
# Check Python AI service
curl http://localhost:8000/health

# Check Java service metrics
curl http://localhost:8080/metrics

# Send a test notification event
curl -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -d '{"eventId":"test-1","userId":"user-1","eventType":"security_alert","message":"Test alert","source":"test","priorityHint":"HIGH","timestamp":"2026-02-27T10:00:00Z","channel":"push"}'
```

---

## Sample Requests & Responses

### 1. Ingest a Critical Security Alert → NOW

```bash
curl -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -d '{
    "eventId": "evt-001",
    "userId": "user-100",
    "eventType": "security_alert",
    "message": "Unauthorized login attempt detected from IP 192.168.1.45",
    "source": "auth-service",
    "priorityHint": "CRITICAL",
    "timestamp": "2026-02-26T10:00:00Z",
    "channel": "push",
    "dedupeKey": "sec-alert-user100-20260226",
    "expiresAt": "2026-02-27T10:00:00Z"
  }'
```

**Response:**
```json
{
  "eventId": "evt-001",
  "decision": "NOW",
  "explanation": "Expiration: passed. Exact duplicate: not found. Near-duplicate: not found. ML score: 0.90. Final score 1.00 >= 0.60 → NOW",
  "priorityScore": 1.0,
  "fallbackUsed": false,
  "processingTimeMs": 45
}
```

### 2. Send a Duplicate → NEVER

```bash
curl -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -d '{
    "eventId": "evt-005",
    "userId": "user-100",
    "eventType": "security_alert",
    "message": "Unauthorized login attempt detected from IP 192.168.1.45",
    "source": "auth-service",
    "priorityHint": "CRITICAL",
    "timestamp": "2026-02-26T10:15:00Z",
    "channel": "push",
    "dedupeKey": "sec-alert-user100-20260226"
  }'
```

**Response:**
```json
{
  "eventId": "evt-005",
  "decision": "NEVER",
  "explanation": "Exact duplicate detected (dedupe_key or content hash match)",
  "priorityScore": 0.0,
  "fallbackUsed": false,
  "processingTimeMs": 5
}
```

### 3. Create a Suppression Rule

```bash
curl -X POST http://localhost:8080/rules/update \
  -H "Content-Type: application/json" \
  -d '{
    "ruleName": "suppress-night-promotions",
    "ruleType": "SUPPRESS",
    "conditionJson": "{\"event_type\": \"promotion\", \"hour_range\": [22, 8]}",
    "actionJson": "{\"decision\": \"NEVER\"}",
    "enabled": true,
    "priority": 10
  }'
```

**Response:**
```json
{
  "status": "success",
  "rule_name": "suppress-night-promotions",
  "message": "Rule created"
}
```

### 4. Get Audit Trail

```bash
curl http://localhost:8080/audit/evt-001
```

**Response:**
```json
[
  {
    "id": 1,
    "eventId": "evt-001",
    "decision": "NOW",
    "explanation": "Expiration: passed. Exact duplicate: not found. ...",
    "timestamp": "2026-02-26T10:00:01Z",
    "fallbackUsed": false,
    "priorityScore": 1.0,
    "processingTimeMs": 45
  }
]
```

### 5. Get Metrics

```bash
curl http://localhost:8080/metrics
```

**Response:**
```json
{
  "totalEventsProcessed": 8,
  "nowCount": 3,
  "laterCount": 2,
  "neverCount": 3,
  "suppressionRate": 0.375,
  "duplicateRate": 0.125,
  "fallbackRate": 0.0,
  "averageDecisionLatencyMs": 28.5,
  "notificationsSent": 3
}
```

---

## Project Structure

```
.
├── .gitignore                        # Git ignore rules (build artifacts, .venv, etc.)
├── README.md                         # This file
├── notification-engine/              # Java Spring Boot service (port 8080)
│   ├── pom.xml
│   └── src/main/java/com/notification/engine/
│       ├── NotificationEngineApplication.java
│       ├── config/
│       │   └── AppConfig.java
│       ├── controller/
│       │   ├── EventController.java
│       │   ├── RulesController.java
│       │   ├── AuditController.java
│       │   └── MetricsController.java
│       ├── dto/
│       │   ├── EventRequest.java
│       │   ├── DecisionResponse.java
│       │   ├── RuleRequest.java
│       │   └── MetricsResponse.java
│       ├── model/
│       │   ├── Decision.java
│       │   ├── Event.java
│       │   ├── Rule.java
│       │   ├── DeferRecord.java
│       │   ├── SuppressionRecord.java
│       │   ├── AuditLog.java
│       │   └── UserHistory.java
│       ├── repository/
│       │   ├── EventRepository.java
│       │   ├── RuleRepository.java
│       │   ├── DeferRecordRepository.java
│       │   ├── SuppressionRecordRepository.java
│       │   └── AuditLogRepository.java
│       └── service/
│           ├── DecisionEngine.java
│           ├── DuplicateDetectionService.java
│           ├── AlertFatigueService.java
│           ├── RulesEngine.java
│           ├── DeferSchedulerService.java
│           ├── PythonAIClient.java
│           ├── FallbackScoringService.java
│           ├── AuditService.java
│           └── MetricsService.java
├── ai-service/                       # Python FastAPI service (port 8000)
│   ├── main.py
│   ├── requirements.txt
│   └── models/
│       ├── schemas.py
│       └── scoring.py
├── sample-events/                    # Test data
│   ├── test_events.json
│   ├── sample_rule_suppress.json
│   └── sample_rule_force_now.json
└── README.md
```

---

## Configuration

Key settings in `notification-engine/src/main/resources/application.yml`:

| Setting | Default | Description |
|---------|---------|-------------|
| `ai-service.base-url` | `http://localhost:8000` | Python AI service URL |
| `ai-service.timeout-ms` | `3000` | Timeout before fallback |
| `fatigue.max-notifications-per-hour` | `20` | Hourly per-user cap |
| `fatigue.cooldown-seconds` | `60` | Minimum gap between notifications |
| `fatigue.channel-cap-per-hour` | `10` | Per-channel hourly cap |
| `fatigue.critical-bypass` | `true` | Critical alerts skip fatigue |
| `duplicate.similarity-threshold` | `0.85` | Near-duplicate threshold |

---

## AI Tooling Disclosure

GitHub Copilot (GPT-5.1) was used to help scaffold parts of this project (Spring Boot wiring, FastAPI boilerplate, and documentation structure). All core decision logic, configuration, and endpoint behaviors were iterated on, reviewed, and tested in this workspace. Please treat this repository as an AI-assisted but human-reviewed prototype implementation for the Cyepro Solutions Notification Prioritization Engine assignment.

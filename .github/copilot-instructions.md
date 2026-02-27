# Notification Prioritization Engine - Copilot Instructions

## Project Overview
Multi-language microservice system for notification prioritization.
- **Java Spring Boot** (port 8080): Core decision engine, event ingestion, rules, audit, metrics
- **Python FastAPI** (port 8000): AI/ML service for priority scoring and text similarity
- **H2 Database**: In-memory persistence for events, rules, audit logs
- **In-memory store**: Redis mock for per-user counters and fatigue tracking

## Project Structure
- `notification-engine/` — Java Spring Boot service (Maven)
- `ai-service/` — Python FastAPI AI/ML service
- `sample-events/` — Test event and rule JSON files

## How to Run
1. Start Python AI service: `cd ai-service && pip install -r requirements.txt && python main.py`
2. Start Java service: `cd notification-engine && mvn clean install && mvn spring-boot:run`

## Key APIs
- `POST /events` — Ingest notification event, returns NOW/LATER/NEVER decision
- `GET /decision/{eventId}` — Retrieve decision for processed event
- `POST /rules/update` — Create/update decision rules
- `GET /rules` — List all rules
- `GET /audit/{eventId}` — Audit trail for an event
- `GET /metrics` — Operational metrics

## Tech Stack
- Java 17, Spring Boot 3.2, Spring Data JPA, H2, WebFlux
- Python 3.10+, FastAPI, Pydantic, Uvicorn

## Development Notes
- Decision engine logic is in `DecisionEngine.java`
- Fallback scoring activates when Python service is unavailable
- All decisions are logged in the audit table with explanations
- Rules are dynamic — update via API without redeploy
- Critical alerts bypass all fatigue restrictions

"""
Notification Prioritization Engine — Python AI/ML Microservice

FastAPI service providing:
  POST /score       → ML-based priority scoring (0–1)
  POST /similarity  → Text similarity detection (0–1)
  GET  /health      → Health check endpoint

This service is called by the Java Spring Boot decision engine.
When unavailable, the Java service falls back to rule-based heuristic scoring.
"""

import time
from contextlib import asynccontextmanager
from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware

from models.schemas import (
    ScoreRequest, ScoreResponse,
    SimilarityRequest, SimilarityResponse,
    HealthResponse,
)
from models.scoring import compute_priority_score, compute_similarity

# ─── Application Setup ──────────────────────────────────────────────

SERVICE_VERSION = "1.0.0"

# Track request metrics in-memory
metrics = {
    "score_requests": 0,
    "similarity_requests": 0,
    "total_score_time_ms": 0.0,
    "total_similarity_time_ms": 0.0,
}


@asynccontextmanager
async def lifespan(app: FastAPI):
    """Startup and shutdown lifecycle."""
    print(f"AI/ML Service v{SERVICE_VERSION} starting up...")
    yield
    print("AI/ML Service shutting down...")


app = FastAPI(
    title="Notification AI/ML Service",
    description="Priority scoring and similarity detection for notification prioritization",
    version=SERVICE_VERSION,
    lifespan=lifespan,
)

# Allow requests from the Java service
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)


# ─── Endpoints ───────────────────────────────────────────────────────

@app.post("/score", response_model=ScoreResponse)
async def score_event(request: ScoreRequest) -> ScoreResponse:
    """
    Compute ML-based priority score for a notification event.

    Input: event_type, message, source, channel, optional priority_hint
    Output: priority_score (0–1), confidence, scoring factors breakdown
    """
    start = time.time()

    try:
        score, confidence, factors = compute_priority_score(
            event_type=request.event_type,
            message=request.message,
            source=request.source,
            channel=request.channel,
            priority_hint=request.priority_hint,
        )

        elapsed_ms = (time.time() - start) * 1000
        metrics["score_requests"] += 1
        metrics["total_score_time_ms"] += elapsed_ms

        return ScoreResponse(
            priority_score=round(score, 4),
            confidence=round(confidence, 4),
            factors=factors,
        )
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"Scoring error: {str(e)}")


@app.post("/similarity", response_model=SimilarityResponse)
async def check_similarity(request: SimilarityRequest) -> SimilarityResponse:
    """
    Compute text similarity between two notification messages.

    Input: message1, message2
    Output: similarity_score (0–1), method used
    """
    start = time.time()

    try:
        score, method = compute_similarity(request.message1, request.message2)

        elapsed_ms = (time.time() - start) * 1000
        metrics["similarity_requests"] += 1
        metrics["total_similarity_time_ms"] += elapsed_ms

        return SimilarityResponse(
            similarity_score=score,
            method=method,
        )
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"Similarity error: {str(e)}")


@app.get("/health", response_model=HealthResponse)
async def health_check() -> HealthResponse:
    """Health check endpoint for the Java service to verify availability."""
    return HealthResponse(
        status="healthy",
        service="notification-ai-service",
        version=SERVICE_VERSION,
    )


@app.get("/ai-metrics")
async def get_metrics():
    """Return internal service metrics."""
    avg_score_time = (
        metrics["total_score_time_ms"] / metrics["score_requests"]
        if metrics["score_requests"] > 0 else 0.0
    )
    avg_similarity_time = (
        metrics["total_similarity_time_ms"] / metrics["similarity_requests"]
        if metrics["similarity_requests"] > 0 else 0.0
    )
    return {
        "score_requests": metrics["score_requests"],
        "similarity_requests": metrics["similarity_requests"],
        "avg_score_time_ms": round(avg_score_time, 2),
        "avg_similarity_time_ms": round(avg_similarity_time, 2),
    }


# ─── Main Entry Point ───────────────────────────────────────────────

if __name__ == "__main__":
    import uvicorn
    uvicorn.run("main:app", host="0.0.0.0", port=8000, reload=True)

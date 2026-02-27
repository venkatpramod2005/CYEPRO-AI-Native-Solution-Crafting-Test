"""
Pydantic schemas for the Python AI/ML service.
Defines request and response models for scoring and similarity endpoints.
"""

from pydantic import BaseModel, Field
from typing import Optional


class ScoreRequest(BaseModel):
    """Request body for the /score endpoint."""
    event_type: str = Field(..., description="Type of the notification event")
    message: str = Field(..., description="Notification message content")
    source: str = Field(..., description="Originating source system")
    channel: str = Field(..., description="Delivery channel (push/email/SMS/in-app)")
    priority_hint: Optional[str] = Field(None, description="Optional priority hint")


class ScoreResponse(BaseModel):
    """Response body for the /score endpoint."""
    priority_score: float = Field(..., ge=0.0, le=1.0, description="Priority score between 0 and 1")
    confidence: float = Field(..., ge=0.0, le=1.0, description="Model confidence")
    factors: dict = Field(default_factory=dict, description="Breakdown of scoring factors")


class SimilarityRequest(BaseModel):
    """Request body for the /similarity endpoint."""
    message1: str = Field(..., description="First message to compare")
    message2: str = Field(..., description="Second message to compare")


class SimilarityResponse(BaseModel):
    """Response body for the /similarity endpoint."""
    similarity_score: float = Field(..., ge=0.0, le=1.0, description="Similarity score between 0 and 1")
    method: str = Field(..., description="Similarity method used")


class HealthResponse(BaseModel):
    """Response body for the /health endpoint."""
    status: str
    service: str
    version: str

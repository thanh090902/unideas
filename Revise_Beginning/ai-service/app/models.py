from typing import Literal

from pydantic import BaseModel, Field


class TextPayload(BaseModel):
    content: str = Field(min_length=1)


class ModerateResponse(BaseModel):
    status: Literal["approved", "rejected"]
    score: float


class DetectUrgencyResponse(BaseModel):
    is_urgent: bool
    reason: str
    confidence: float

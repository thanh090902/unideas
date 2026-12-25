import json
import logging

from fastapi import FastAPI

from app.groq_client import ask_groq
from app.models import DetectUrgencyResponse, ModerateResponse, TextPayload

logger = logging.getLogger("unideas.ai")

app = FastAPI(title="Unideas AI Service", version="1.0.0")


# ================= HEALTH =================
# Used by the deploy platform's health check (Render, etc.) - does not call Groq, just confirms the service is running.
@app.get("/health")
def health() -> dict:
    return {"status": "UP"}

# Just a single word ("Toxic" or "Safe"); temperature=0 so the result is stable (not random
# across repeated calls on the same content). max_tokens=150 (not just a few tokens) because the current
# reasoning model spends tokens on the "thinking" part (message.reasoning) before it emits the actual
# answer - too few tokens and the answer gets truncated (see ask_groq in groq_client.py).
MODERATE_PROMPT = """You are a content moderator for an online course discussion forum.
Task: classify the text as 'Toxic' or 'Safe'.
Rules:
- Complaints about course quality, instructor, or platform issues are strictly 'Safe'.
- Constructive criticism and negative feedback are 'Safe'.
- Only profanity, slurs, personal attacks, harassment, and hate speech are 'Toxic'.

Text: '{content}'
Output EXACTLY ONE WORD (Safe or Toxic). Do not output any other text."""

URGENCY_PROMPT = """You are a safety triage assistant for an online course platform. Classify whether
the text below describes a genuine emergency that needs a human instructor's immediate attention.
Treat these as urgent: self-harm or suicidal ideation, a medical emergency or accident, serious
exam-cheating in progress, or bullying/harassment describing an ongoing threat.
Do NOT treat as urgent: normal complaints, technical issues, feature requests, or general negative
feedback about the course.

Text: '{content}'

Respond in valid JSON with exactly these keys:
"is_urgent": true or false,
"reason": a short sentence explaining the classification,
"confidence": a number between 0 and 1."""


# ================= MODERATE =================
@app.post("/api/v1/moderate", response_model=ModerateResponse)
def moderate(payload: TextPayload) -> ModerateResponse:
    try:
        verdict = ask_groq(MODERATE_PROMPT.format(content=payload.content), max_tokens=150).lower()
    except Exception:
        # An infrastructure error (Groq timeout/down) must not block the user's post submission - fail
        # open toward "approved", in the same spirit as the GlobalExceptionHandler on the Java backend:
        # don't let an infrastructure error interrupt the core business flow.
        logger.exception("Groq call failed for /moderate, failing open to approved")
        return ModerateResponse(status="approved", score=0.0)

    if "toxic" in verdict:
        return ModerateResponse(status="rejected", score=0.99)
    return ModerateResponse(status="approved", score=0.01)


# ================= DETECT URGENCY =================
@app.post("/api/v1/detect-urgency", response_model=DetectUrgencyResponse)
def detect_urgency(payload: TextPayload) -> DetectUrgencyResponse:
    # Real bug (found on 11/17): this endpoint was missing max_tokens and so hit exactly the same
    # issue already fixed for /moderate (see the comment above MODERATE_PROMPT) - not passing max_tokens
    # means the server's default value is used, which is too small to hold both the "thinking" part
    # (message.reasoning) AND the 3-key JSON + reason sentence that need to be returned, so the content
    # gets truncated/empty, json.loads fails, and it fails open to not-urgent 100% of the time - exactly
    # as if it were "genuinely not urgent". 400 tokens is enough for a short JSON + reasoning_effort=low.
    try:
        raw = ask_groq(URGENCY_PROMPT.format(content=payload.content), json_mode=True, max_tokens=400)
        parsed = json.loads(raw)
        return DetectUrgencyResponse(
            is_urgent=bool(parsed.get("is_urgent", False)),
            reason=str(parsed.get("reason", "")),
            confidence=float(parsed.get("confidence", 0.0)),
        )
    except Exception:
        # Fail open just like /moderate: never let a Groq error turn a normal post into a
        # false-positive urgent one (which would needlessly bother the instructor) or block posting.
        logger.exception("Groq call failed for /detect-urgency, failing open to not-urgent")
        return DetectUrgencyResponse(is_urgent=False, reason="AI service unavailable", confidence=0.0)

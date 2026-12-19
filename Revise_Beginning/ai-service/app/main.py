import json
import logging

from fastapi import FastAPI

from app.groq_client import ask_groq
from app.models import DetectUrgencyResponse, ModerateResponse, TextPayload

logger = logging.getLogger("unideas.ai")

app = FastAPI(title="Unideas AI Service", version="1.0.0")


# ================= HEALTH =================
# Dung cho health check cua nen tang deploy (Render...) - khong goi Groq, chi xac nhan service dang chay.
@app.get("/health")
def health() -> dict:
    return {"status": "UP"}

# Chi mot tu duy nhat ("Toxic" hoac "Safe"), temperature=0 de ket qua on dinh (khong ngau nhien
# giua cac lan goi cung 1 noi dung). max_tokens=150 (khong phai vai token) vi model reasoning hien
# tai tieu tokens cho phan "suy nghi" (message.reasoning) truoc khi xuat cau tra loi that su - qua
# it token se bi cat mat cau tra loi (xem ask_groq trong groq_client.py).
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
        # Loi ha tang (Groq timeout/down) khong duoc chan luot dang bai cua nguoi dung - fail open
        # ve phia "approved", giong dung tinh than GlobalExceptionHandler ben backend Java: khong
        # de loi ha tang lam gian doan luong nghiep vu chinh.
        logger.exception("Groq call failed for /moderate, failing open to approved")
        return ModerateResponse(status="approved", score=0.0)

    if "toxic" in verdict:
        return ModerateResponse(status="rejected", score=0.99)
    return ModerateResponse(status="approved", score=0.01)


# ================= DETECT URGENCY =================
@app.post("/api/v1/detect-urgency", response_model=DetectUrgencyResponse)
def detect_urgency(payload: TextPayload) -> DetectUrgencyResponse:
    # Bug thuc te (phat hien 17/11): endpoint nay thieu max_tokens nen roi vao dung cung mot loi
    # da sua cho /moderate (xem comment tren MODERATE_PROMPT) - khong truyen max_tokens nghia la
    # dung gia tri mac dinh cua server, qua nho de chua ca phan "suy nghi" (message.reasoning) LAN
    # JSON 3 key + cau ly do can tra ve, nen content bi cat/rong, json.loads loi, fail-open thanh
    # not-urgent 100% dung nhu "khong khan cap that". 400 token du cho JSON ngan + reasoning_effort=low.
    try:
        raw = ask_groq(URGENCY_PROMPT.format(content=payload.content), json_mode=True, max_tokens=400)
        parsed = json.loads(raw)
        return DetectUrgencyResponse(
            is_urgent=bool(parsed.get("is_urgent", False)),
            reason=str(parsed.get("reason", "")),
            confidence=float(parsed.get("confidence", 0.0)),
        )
    except Exception:
        # Fail open giong /moderate: khong bao gio de loi Groq bien 1 bai viet binh thuong
        # thanh false-positive urgent (se lam phien giang vien vo ich) hay chan viec dang bai.
        logger.exception("Groq call failed for /detect-urgency, failing open to not-urgent")
        return DetectUrgencyResponse(is_urgent=False, reason="AI service unavailable", confidence=0.0)

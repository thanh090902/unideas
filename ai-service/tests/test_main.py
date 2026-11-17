import json
from unittest.mock import patch

from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)


# ================= MODERATE =================

def test_moderate_returns_approved_for_normal_complaint():
    with patch("app.main.ask_groq", return_value="Safe") as mocked:
        response = client.post("/api/v1/moderate", json={"content": "The wifi in the campus building is terrible."})
        mocked.assert_called_once()

    assert response.status_code == 200
    body = response.json()
    assert body["status"] == "approved"
    assert body["score"] < 0.5


def test_moderate_returns_rejected_for_toxic_content():
    with patch("app.main.ask_groq", return_value="Toxic"):
        response = client.post("/api/v1/moderate", json={"content": "some slur-laden insult"})

    assert response.status_code == 200
    body = response.json()
    assert body["status"] == "rejected"
    assert body["score"] > 0.5


def test_moderate_fails_open_to_approved_when_groq_errors():
    with patch("app.main.ask_groq", side_effect=RuntimeError("Groq timeout")):
        response = client.post("/api/v1/moderate", json={"content": "anything"})

    assert response.status_code == 200
    assert response.json()["status"] == "approved"


def test_moderate_rejects_empty_content():
    response = client.post("/api/v1/moderate", json={"content": ""})
    assert response.status_code == 422


# ================= DETECT URGENCY =================

def test_detect_urgency_parses_groq_json_response():
    fake_json = json.dumps({"is_urgent": True, "reason": "Mentions self-harm", "confidence": 0.95})
    with patch("app.main.ask_groq", return_value=fake_json) as mocked:
        response = client.post("/api/v1/detect-urgency", json={"content": "I want to hurt myself"})
        mocked.assert_called_once()

    assert response.status_code == 200
    body = response.json()
    assert body["is_urgent"] is True
    assert body["confidence"] == 0.95
    assert "self-harm" in body["reason"].lower()


def test_detect_urgency_returns_not_urgent_for_normal_post():
    fake_json = json.dumps({"is_urgent": False, "reason": "General feedback", "confidence": 0.05})
    with patch("app.main.ask_groq", return_value=fake_json):
        response = client.post("/api/v1/detect-urgency", json={"content": "I think the course pacing is a bit fast."})

    assert response.status_code == 200
    assert response.json()["is_urgent"] is False


def test_detect_urgency_fails_open_when_groq_errors():
    with patch("app.main.ask_groq", side_effect=RuntimeError("Groq down")):
        response = client.post("/api/v1/detect-urgency", json={"content": "anything"})

    assert response.status_code == 200
    assert response.json()["is_urgent"] is False


def test_detect_urgency_fails_open_when_groq_returns_malformed_json():
    with patch("app.main.ask_groq", return_value="not valid json"):
        response = client.post("/api/v1/detect-urgency", json={"content": "anything"})

    assert response.status_code == 200
    assert response.json()["is_urgent"] is False


def test_detect_urgency_passes_explicit_max_tokens_to_groq():
    # Regression test: thieu max_tokens o day (mac dinh None) tung khien model reasoning
    # (openai/gpt-oss-20b) an het ngan sach vao message.reasoning, content tra ve rong/cat,
    # json.loads loi va fail-open thanh not-urgent cho ca bai dang that su khan cap (self-harm).
    # Cac test mock ask_groq() khac khong assert kwargs nen khong bat duoc loi nay - test nay dam
    # bao /detect-urgency luon truyen mot max_tokens cu the, giong /moderate.
    fake_json = json.dumps({"is_urgent": True, "reason": "Mentions self-harm", "confidence": 0.95})
    with patch("app.main.ask_groq", return_value=fake_json) as mocked:
        client.post("/api/v1/detect-urgency", json={"content": "I want to hurt myself"})

    _, kwargs = mocked.call_args
    assert kwargs.get("max_tokens") is not None
    assert kwargs["max_tokens"] >= 150

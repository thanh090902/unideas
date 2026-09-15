from groq import Groq

from app.config import settings

_client: Groq | None = None


def _get_client() -> Groq:
    global _client
    if _client is None:
        _client = Groq(api_key=settings.groq_api_key)
    return _client


# Tach rieng ham nay de test co the monkeypatch thay vi goi Groq that (xem tests/ - pytest mock
# Groq client, dung nhu spec: "AI service: pytest (mock Groq client)").
def ask_groq(prompt: str, *, json_mode: bool = False, max_tokens: int | None = None, temperature: float = 0) -> str:
    client = _get_client()
    completion = client.chat.completions.create(
        messages=[{"role": "user", "content": prompt}],
        model=settings.groq_model,
        temperature=temperature,
        max_tokens=max_tokens,
        response_format={"type": "json_object"} if json_mode else None,
    )
    return completion.choices[0].message.content.strip()

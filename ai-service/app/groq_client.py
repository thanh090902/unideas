from groq import Groq

from app.config import settings

_client: Groq | None = None


def _get_client() -> Groq:
    global _client
    if _client is None:
        _client = Groq(api_key=settings.groq_api_key)
    return _client


# This function is kept separate so tests can monkeypatch it instead of calling the real Groq (see
# tests/ - pytest mocks the Groq client, matching the spec: "AI service: pytest (mock Groq client)").
#
# reasoning_effort="low": the current model (openai/gpt-oss-20b) is a reasoning model - it "thinks"
# using a separate set of tokens (message.reasoning) BEFORE emitting the actual answer into
# message.content, deducted straight from the same max_tokens budget. If the effort isn't lowered to
# the minimum, the actual answer can end up truncated (empty content, finish_reason="length") even
# though max_tokens is still plenty - confirmed by real testing on 9/20 when switching from
# llama-3.3-70b-versatile (deprecated by Groq) to this model.
def ask_groq(prompt: str, *, json_mode: bool = False, max_tokens: int | None = None, temperature: float = 0) -> str:
    client = _get_client()
    completion = client.chat.completions.create(
        messages=[{"role": "user", "content": prompt}],
        model=settings.groq_model,
        temperature=temperature,
        max_tokens=max_tokens,
        reasoning_effort="low",
        response_format={"type": "json_object"} if json_mode else None,
    )
    return completion.choices[0].message.content.strip()

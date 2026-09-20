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
#
# reasoning_effort="low": model hien tai (openai/gpt-oss-20b) la reasoning model - no "suy nghi"
# bang mot so token rieng (message.reasoning) TRUOC KHI xuat cau tra loi vao message.content, tru
# thang vao cung ngan sach max_tokens. Neu khong ha effort xuong thap nhat, cau tra loi thuc su co
# the bi cat mat (content rong, finish_reason="length") du max_tokens con du - da xac nhan bang
# test that 20/09 khi doi tu llama-3.3-70b-versatile (Groq ngung ho tro) sang model nay.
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

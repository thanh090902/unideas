from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    # Khong bao gio hardcode gia tri that - doc qua bien moi truong, giong quy uoc secret cua
    # backend Spring (xem CLAUDE.md muc 4). Thieu key khong lam service crash luc khoi dong,
    # chi that bai co kiem soat luc thuc su goi Groq (xem groq_client.py).
    groq_api_key: str = ""
    # llama-3.3-70b-versatile bi Groq ngung ho tro sau luc chon ban dau (xac nhan 20/09 qua
    # /openai/v1/models - tra ve model_not_found). Doi sang openai/gpt-oss-20b: con duoc liet ke
    # chinh thuc (khong phai Preview nhu ban openai/gpt-oss-safeguard-20b chuyen bieu an toan),
    # ho tro JSON object mode, da ngon ngu - phu hop prompt tieng Anh/noi dung tieng Viet cua du an.
    groq_model: str = "openai/gpt-oss-20b"

    model_config = SettingsConfigDict(env_prefix="")


settings = Settings()

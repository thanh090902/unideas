from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    # Khong bao gio hardcode gia tri that - doc qua bien moi truong, giong quy uoc secret cua
    # backend Spring (xem CLAUDE.md muc 4). Thieu key khong lam service crash luc khoi dong,
    # chi that bai co kiem soat luc thuc su goi Groq (xem groq_client.py).
    groq_api_key: str = ""
    groq_model: str = "llama-3.3-70b-versatile"

    model_config = SettingsConfigDict(env_prefix="")


settings = Settings()

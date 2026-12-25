from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    # Never hardcode the real value - read it from an environment variable, matching the secret
    # convention of the Spring backend (see CLAUDE.md section 4). A missing key doesn't crash the
    # service at startup, it only fails in a controlled way when Groq is actually called (see groq_client.py).
    groq_api_key: str = ""
    # llama-3.3-70b-versatile was deprecated by Groq after the initial choice (confirmed on 9/20 via
    # /openai/v1/models - returned model_not_found). Switched to openai/gpt-oss-20b: still listed
    # officially (not a Preview like the openai/gpt-oss-safeguard-20b safety-specialized variant),
    # supports JSON object mode, multilingual - fits the project's English prompts / Vietnamese content.
    groq_model: str = "openai/gpt-oss-20b"

    # env_file: convenience for local dev (reads GROQ_API_KEY from ai-service/.env, already gitignored) -
    # in production (Render) the environment variable is still injected directly; a real env var always
    # takes priority over the .env file.
    model_config = SettingsConfigDict(env_prefix="", env_file=".env")


settings = Settings()

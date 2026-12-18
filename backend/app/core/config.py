from pathlib import Path
from typing import List
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    app_name: str = "MX Offline Companion API"
    environment: str = "development"
    database_url: str = "sqlite+aiosqlite:///./mx_companion.db"
    jwt_secret_key: str = "dev-secret-change-in-production-at-least-32-bytes"
    jwt_algorithm: str = "HS256"
    access_token_expire_minutes: int = 30
    refresh_token_expire_days: int = 14
    subtitle_storage_dir: str = "./storage/subtitles"
    max_subtitle_bytes: int = 5 * 1024 * 1024
    cors_origins: str = "http://localhost:3000,http://127.0.0.1:3000"
    seed_demo_catalog: bool = True

    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )

    @property
    def cors_origin_list(self) -> List[str]:
        return [o.strip() for o in self.cors_origins.split(",") if o.strip()]

    @property
    def subtitle_storage_path(self) -> Path:
        path = Path(self.subtitle_storage_dir)
        path.mkdir(parents=True, exist_ok=True)
        return path


settings = Settings()

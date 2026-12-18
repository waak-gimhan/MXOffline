from datetime import datetime
from typing import Literal

from pydantic import BaseModel, EmailStr, Field


class RegisterRequest(BaseModel):
    email: EmailStr
    password: str = Field(min_length=8, max_length=128)
    display_name: str = Field(min_length=2, max_length=120)


class LoginRequest(BaseModel):
    email: EmailStr
    password: str = Field(min_length=1, max_length=128)


class RefreshRequest(BaseModel):
    refresh_token: str = Field(min_length=16)


class UserOut(BaseModel):
    id: str
    email: EmailStr
    display_name: str
    created_at: datetime

    model_config = {"from_attributes": True}


class TokenPairResponse(BaseModel):
    access_token: str
    refresh_token: str
    token_type: str = "bearer"
    user: UserOut


class SubtitleOut(BaseModel):
    id: str
    media_type: str
    title: str
    series_id: int | None = None
    season_number: int | None = None
    episode_number: int | None = None
    language_code: str
    language_label: str
    format: str
    sha256: str
    license_type: str
    attribution: str | None = None
    download_count: int
    created_at: datetime

    model_config = {"from_attributes": True}


class SubtitleSearchResponse(BaseModel):
    total: int
    items: list[SubtitleOut]


class EpisodeMetadataCreate(BaseModel):
    season_number: int = Field(ge=1, le=99)
    episode_number: int = Field(ge=1, le=999)
    title: str = Field(min_length=1, max_length=255)
    overview: str | None = None


class EpisodeMetadataOut(BaseModel):
    id: int
    season_number: int
    episode_number: int
    title: str
    overview: str | None = None

    model_config = {"from_attributes": True}


class SeriesMetadataCreate(BaseModel):
    title: str = Field(min_length=1, max_length=255)
    year: int | None = Field(default=None, ge=1900, le=2100)
    overview: str | None = None
    poster_url: str | None = None
    imdb_id: str | None = None
    episodes: list[EpisodeMetadataCreate] = Field(default_factory=list)


class SeriesSummaryOut(BaseModel):
    id: int
    title: str
    year: int | None = None
    overview: str | None = None
    poster_url: str | None = None
    imdb_id: str | None = None

    model_config = {"from_attributes": True}


class SeriesDetailOut(SeriesSummaryOut):
    episodes: list[EpisodeMetadataOut] = Field(default_factory=list)


class WatchlistUpsertRequest(BaseModel):
    title: str = Field(min_length=1, max_length=255)
    media_type: Literal["movie", "series"] = "movie"
    status: Literal["watching", "completed", "plan_to_watch"] = "plan_to_watch"
    series_id: int | None = None


class WatchlistItemOut(BaseModel):
    id: int
    title: str
    media_type: str
    status: str
    series_id: int | None = None
    updated_at: datetime

    model_config = {"from_attributes": True}

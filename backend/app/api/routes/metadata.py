from fastapi import APIRouter, Depends, HTTPException, Query, status
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy.orm import selectinload

from app.api.deps import get_current_user
from app.db.session import get_db
from app.models.entities import EpisodeMetadata, SeriesMetadata, User
from app.schemas.schemas import SeriesDetailOut, SeriesMetadataCreate, SeriesSummaryOut
from app.services.subtitle_validator import normalize_title

router = APIRouter(prefix="/api/v1/metadata", tags=["Metadata"])


@router.get("/series", response_model=list[SeriesSummaryOut])
async def list_series(
    q: str = Query(default="", max_length=200),
    limit: int = Query(default=25, ge=1, le=100),
    offset: int = Query(default=0, ge=0),
    db: AsyncSession = Depends(get_db),
) -> list[SeriesSummaryOut]:
    stmt = select(SeriesMetadata)
    norm_q = normalize_title(q)
    if norm_q:
        stmt = stmt.where(SeriesMetadata.normalized_title.ilike(f"%{norm_q}%"))
    rows = (
        await db.execute(stmt.order_by(SeriesMetadata.title.asc()).limit(limit).offset(offset))
    ).scalars().all()
    return [SeriesSummaryOut.model_validate(r) for r in rows]


@router.get("/series/{series_id}", response_model=SeriesDetailOut)
async def get_series_detail(series_id: int, db: AsyncSession = Depends(get_db)) -> SeriesDetailOut:
    stmt = (
        select(SeriesMetadata)
        .options(selectinload(SeriesMetadata.episodes))
        .where(SeriesMetadata.id == series_id)
    )
    series = (await db.execute(stmt)).scalar_one_or_none()
    if series is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Series metadata not found.")
    series.episodes.sort(key=lambda ep: (ep.season_number, ep.episode_number))
    return SeriesDetailOut.model_validate(series)


@router.post("/series", response_model=SeriesDetailOut, status_code=status.HTTP_201_CREATED)
async def create_series_metadata(
    payload: SeriesMetadataCreate,
    _: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
) -> SeriesDetailOut:
    norm = normalize_title(payload.title)
    existing = (
        await db.execute(select(SeriesMetadata).where(SeriesMetadata.normalized_title == norm))
    ).scalar_one_or_none()
    if existing is not None:
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="Series already exists.")

    series = SeriesMetadata(
        title=payload.title.strip(),
        normalized_title=norm,
        year=payload.year,
        overview=payload.overview,
        poster_url=payload.poster_url,
        imdb_id=payload.imdb_id,
        episodes=[
            EpisodeMetadata(
                season_number=ep.season_number,
                episode_number=ep.episode_number,
                title=ep.title.strip(),
                overview=ep.overview,
            )
            for ep in payload.episodes
        ],
    )
    db.add(series)
    await db.commit()
    return await get_series_detail(series.id, db)

import uuid
from typing import Literal

from fastapi import APIRouter, Depends, File, Form, HTTPException, Query, UploadFile, status
from fastapi.responses import Response
from sqlalchemy import func, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.api.deps import get_current_user
from app.core.config import settings
from app.db.session import get_db
from app.models.entities import SubtitleRecord, User
from app.schemas.schemas import SubtitleOut, SubtitleSearchResponse
from app.services.subtitle_validator import normalize_title, validate_subtitle_bytes

router = APIRouter(prefix="/api/v1/subtitles", tags=["Subtitles"])


@router.get("/search", response_model=SubtitleSearchResponse)
async def search_subtitles(
    q: str = Query(default="", max_length=200),
    media_type: Literal["movie", "episode"] | None = Query(default=None),
    season: int | None = Query(default=None, ge=1, le=99),
    episode: int | None = Query(default=None, ge=1, le=999),
    language_code: str | None = Query(default=None, max_length=16),
    limit: int = Query(default=25, ge=1, le=100),
    offset: int = Query(default=0, ge=0),
    db: AsyncSession = Depends(get_db),
) -> SubtitleSearchResponse:
    stmt = select(SubtitleRecord)
    count_stmt = select(func.count()).select_from(SubtitleRecord)

    norm_q = normalize_title(q)
    if norm_q:
        pattern = f"%{norm_q}%"
        stmt = stmt.where(SubtitleRecord.normalized_title.ilike(pattern))
        count_stmt = count_stmt.where(SubtitleRecord.normalized_title.ilike(pattern))

    if media_type is not None:
        stmt = stmt.where(SubtitleRecord.media_type == media_type)
        count_stmt = count_stmt.where(SubtitleRecord.media_type == media_type)

    if season is not None:
        stmt = stmt.where(SubtitleRecord.season_number == season)
        count_stmt = count_stmt.where(SubtitleRecord.season_number == season)

    if episode is not None:
        stmt = stmt.where(SubtitleRecord.episode_number == episode)
        count_stmt = count_stmt.where(SubtitleRecord.episode_number == episode)

    if language_code:
        code = language_code.strip().lower()
        stmt = stmt.where(SubtitleRecord.language_code == code)
        count_stmt = count_stmt.where(SubtitleRecord.language_code == code)

    total = (await db.execute(count_stmt)).scalar_one()
    rows = (
        await db.execute(
            stmt.order_by(SubtitleRecord.download_count.desc(), SubtitleRecord.created_at.desc())
            .limit(limit)
            .offset(offset)
        )
    ).scalars().all()

    return SubtitleSearchResponse(
        total=total,
        items=[SubtitleOut.model_validate(r) for r in rows],
    )


@router.post("", response_model=SubtitleOut, status_code=status.HTTP_201_CREATED)
async def upload_subtitle(
    title: str = Form(..., min_length=1, max_length=255),
    media_type: Literal["movie", "episode"] = Form("movie"),
    language_code: str = Form(..., min_length=2, max_length=16),
    language_label: str = Form(..., min_length=2, max_length=64),
    license_type: str = Form("CC-BY-4.0", min_length=2, max_length=120),
    attribution: str | None = Form(default=None, max_length=255),
    series_id: int | None = Form(default=None),
    season_number: int | None = Form(default=None),
    episode_number: int | None = Form(default=None),
    file: UploadFile = File(...),
    current_user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
) -> SubtitleOut:
    raw_bytes = await file.read(settings.max_subtitle_bytes + 1)
    try:
        validated = validate_subtitle_bytes(
            raw_bytes=raw_bytes,
            filename=file.filename,
            max_bytes=settings.max_subtitle_bytes,
        )
    except ValueError as exc:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail=str(exc)) from exc

    sub_id = str(uuid.uuid4())
    storage_key = f"{sub_id}.{validated.format}"
    target_path = (settings.subtitle_storage_path / storage_key).resolve()
    if target_path.parent != settings.subtitle_storage_path.resolve():
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Invalid storage path.")
    target_path.write_bytes(validated.utf8_bytes)

    record = SubtitleRecord(
        id=sub_id,
        media_type=media_type,
        title=title.strip(),
        normalized_title=normalize_title(title),
        series_id=series_id,
        season_number=season_number,
        episode_number=episode_number,
        language_code=language_code.strip().lower(),
        language_label=language_label.strip(),
        format=validated.format,
        file_storage_key=storage_key,
        sha256=validated.sha256,
        license_type=license_type.strip(),
        attribution=attribution.strip() if attribution else None,
        uploaded_by_user_id=current_user.id,
    )
    db.add(record)
    await db.commit()
    await db.refresh(record)
    return SubtitleOut.model_validate(record)


@router.get("/{subtitle_id}/download")
async def download_subtitle(
    subtitle_id: str,
    db: AsyncSession = Depends(get_db),
) -> Response:
    result = await db.execute(select(SubtitleRecord).where(SubtitleRecord.id == subtitle_id))
    record = result.scalar_one_or_none()
    if record is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Subtitle not found.")

    file_path = (settings.subtitle_storage_path / record.file_storage_key).resolve()
    if file_path.parent != settings.subtitle_storage_path.resolve() or not file_path.exists():
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Subtitle file missing from storage.")

    content = file_path.read_bytes()
    record.download_count += 1
    await db.commit()

    media_mime = "text/vtt; charset=utf-8" if record.format == "vtt" else "application/x-subrip; charset=utf-8"
    safe_name = f"{normalize_title(record.title).replace(' ', '_')}_{record.language_code}.{record.format}"
    return Response(
        content=content,
        media_type=media_mime,
        headers={
            "Content-Disposition": f'attachment; filename="{safe_name}"',
            "X-Content-Type-Options": "nosniff",
            "X-Subtitle-Sha256": record.sha256,
        },
    )

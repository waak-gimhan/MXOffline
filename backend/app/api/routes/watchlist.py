from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from app.api.deps import get_current_user
from app.db.session import get_db
from app.models.entities import User, UserWatchlist
from app.schemas.schemas import WatchlistItemOut, WatchlistUpsertRequest
from app.services.subtitle_validator import normalize_title

router = APIRouter(prefix="/api/v1/watchlist", tags=["Watchlist"])


@router.get("", response_model=list[WatchlistItemOut])
async def list_watchlist(
    current_user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
) -> list[WatchlistItemOut]:
    rows = (
        await db.execute(
            select(UserWatchlist)
            .where(UserWatchlist.user_id == current_user.id)
            .order_by(UserWatchlist.updated_at.desc())
        )
    ).scalars().all()
    return [WatchlistItemOut.model_validate(r) for r in rows]


@router.post("", response_model=WatchlistItemOut, status_code=status.HTTP_200_OK)
async def upsert_watchlist_item(
    payload: WatchlistUpsertRequest,
    current_user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
) -> WatchlistItemOut:
    norm = normalize_title(payload.title)
    existing = (
        await db.execute(
            select(UserWatchlist).where(
                UserWatchlist.user_id == current_user.id,
                UserWatchlist.normalized_title == norm,
            )
        )
    ).scalar_one_or_none()

    if existing is None:
        item = UserWatchlist(
            user_id=current_user.id,
            series_id=payload.series_id,
            title=payload.title.strip(),
            normalized_title=norm,
            media_type=payload.media_type,
            status=payload.status,
        )
        db.add(item)
        await db.commit()
        await db.refresh(item)
        return WatchlistItemOut.model_validate(item)

    existing.title = payload.title.strip()
    existing.media_type = payload.media_type
    existing.status = payload.status
    existing.series_id = payload.series_id
    await db.commit()
    await db.refresh(existing)
    return WatchlistItemOut.model_validate(existing)


@router.delete("/{item_id}", status_code=status.HTTP_204_NO_CONTENT)
async def delete_watchlist_item(
    item_id: int,
    current_user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
) -> None:
    item = (
        await db.execute(
            select(UserWatchlist).where(
                UserWatchlist.id == item_id,
                UserWatchlist.user_id == current_user.id,
            )
        )
    ).scalar_one_or_none()
    if item is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Watchlist item not found.")
    await db.delete(item)
    await db.commit()

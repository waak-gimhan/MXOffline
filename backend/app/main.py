from contextlib import asynccontextmanager

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from app.api.routes import auth, metadata, subtitles, watchlist
from app.core.config import settings
from app.db.base import Base
from app.db.session import async_session_factory, engine
from app.seed import seed_demo_catalog


@asynccontextmanager
async def lifespan(_: FastAPI):
    async with engine.begin() as conn:
        await conn.run_sync(Base.metadata.create_all)
    async with async_session_factory() as session:
        await seed_demo_catalog(session)
    yield


app = FastAPI(
    title=settings.app_name,
    version="0.1.0",
    description="Companion REST API for MX Offline Media Player (subtitle discovery, series metadata, accounts, and watchlist sync). Never hosts or uploads personal videos.",
    lifespan=lifespan,
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=settings.cors_origin_list,
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

app.include_router(auth.router)
app.include_router(subtitles.router)
app.include_router(metadata.router)
app.include_router(watchlist.router)


@app.get("/health", tags=["Health"])
async def health_check() -> dict[str, str]:
    return {"status": "ok", "service": settings.app_name}

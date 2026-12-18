import uuid

from sqlalchemy import func, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import settings
from app.models.entities import EpisodeMetadata, SeriesMetadata, SubtitleRecord
from app.services.subtitle_validator import normalize_title, validate_subtitle_bytes

SAMPLE_SUBTITLES = [
    {
        "title": "Big Buck Bunny",
        "media_type": "movie",
        "language_code": "en",
        "language_label": "English",
        "filename": "big_buck_bunny_en.srt",
        "license_type": "CC-BY-3.0",
        "attribution": "Blender Foundation (peach.blender.org)",
        "content": (
            "1\n00:00:01,000 --> 00:00:05,000\nBig Buck Bunny — Open Movie Project.\n\n"
            "2\n00:00:06,000 --> 00:00:10,500\nA gentle giant meets three mischievous rodents.\n"
        ),
    },
    {
        "title": "Big Buck Bunny",
        "media_type": "movie",
        "language_code": "es",
        "language_label": "Spanish",
        "filename": "big_buck_bunny_es.vtt",
        "license_type": "CC-BY-3.0",
        "attribution": "Blender Foundation (peach.blender.org)",
        "content": (
            "WEBVTT\n\n"
            "00:01.000 --> 00:05.000\nBig Buck Bunny — Proyecto de Película Abierta.\n\n"
            "00:06.000 --> 00:10.500\nUn gigante amable conoce a tres roedores traviesos.\n"
        ),
    },
    {
        "title": "Sintel",
        "media_type": "movie",
        "language_code": "en",
        "language_label": "English",
        "filename": "sintel_en.srt",
        "license_type": "CC-BY-3.0",
        "attribution": "Blender Foundation (durian.blender.org)",
        "content": (
            "1\n00:00:02,000 --> 00:00:06,000\nWhere did you come from, little Scales?\n\n"
            "2\n00:00:07,000 --> 00:00:11,000\nEvery journey begins with a single step.\n"
        ),
    },
    {
        "title": "Cosmos Laundromat",
        "media_type": "episode",
        "season_number": 1,
        "episode_number": 1,
        "language_code": "en",
        "language_label": "English",
        "filename": "cosmos_laundromat_s01e01_en.vtt",
        "license_type": "CC-BY-4.0",
        "attribution": "Blender Institute",
        "content": (
            "WEBVTT\n\n"
            "00:01.500 --> 00:05.500\nWelcome to the island, Franck.\n\n"
            "00:06.000 --> 00:10.000\nYou only live once, unless you sign the contract.\n"
        ),
    },
]


async def seed_demo_catalog(db: AsyncSession) -> None:
    if not settings.seed_demo_catalog:
        return

    existing_sub_count = (await db.execute(select(func.count()).select_from(SubtitleRecord))).scalar_one()
    if existing_sub_count > 0:
        return

    series_norm = normalize_title("Cosmos Laundromat")
    series = (
        await db.execute(select(SeriesMetadata).where(SeriesMetadata.normalized_title == series_norm))
    ).scalar_one_or_none()
    if series is None:
        series = SeriesMetadata(
            title="Cosmos Laundromat",
            normalized_title=series_norm,
            year=2015,
            overview="On a desolate island, a suicidal sheep meets a quirky salesman offering a lifetime of adventures.",
            episodes=[
                EpisodeMetadata(
                    season_number=1,
                    episode_number=1,
                    title="First Cycle",
                    overview="Franck encounters Victor on the island.",
                )
            ],
        )
        db.add(series)
        await db.flush()

    for item in SAMPLE_SUBTITLES:
        validated = validate_subtitle_bytes(
            raw_bytes=item["content"].encode("utf-8"),
            filename=item["filename"],
            max_bytes=settings.max_subtitle_bytes,
        )
        sub_id = str(uuid.uuid4())
        storage_key = f"{sub_id}.{validated.format}"
        (settings.subtitle_storage_path / storage_key).write_bytes(validated.utf8_bytes)

        db.add(
            SubtitleRecord(
                id=sub_id,
                media_type=item["media_type"],
                title=item["title"],
                normalized_title=normalize_title(item["title"]),
                series_id=series.id if item["title"] == "Cosmos Laundromat" else None,
                season_number=item.get("season_number"),
                episode_number=item.get("episode_number"),
                language_code=item["language_code"],
                language_label=item["language_label"],
                format=validated.format,
                file_storage_key=storage_key,
                sha256=validated.sha256,
                license_type=item["license_type"],
                attribution=item["attribution"],
            )
        )

    await db.commit()

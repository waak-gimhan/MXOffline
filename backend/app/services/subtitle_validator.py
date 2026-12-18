import hashlib
import re
from dataclasses import dataclass

SRT_TIMING_RE = re.compile(
    r"^\s*\d{1,2}:\d{2}:\d{2}[,.]\d{3}\s*-->\s*\d{1,2}:\d{2}:\d{2}[,.]\d{3}.*$",
    re.MULTILINE,
)
VTT_TIMING_RE = re.compile(
    r"^\s*(?:\d{1,2}:)?\d{2}:\d{2}[.,]\d{3}\s*-->\s*(?:\d{1,2}:)?\d{2}:\d{2}[.,]\d{3}.*$",
    re.MULTILINE,
)


@dataclass(frozen=True)
class ValidatedSubtitle:
    format: str  # "srt" | "vtt"
    utf8_bytes: bytes
    sha256: str


def normalize_title(title: str) -> str:
    return re.sub(r"[^a-z0-9]+", " ", title.lower()).strip()


def decode_to_utf8(raw_bytes: bytes) -> str:
    if not raw_bytes:
        raise ValueError("Subtitle file is empty.")
    if raw_bytes.startswith(b"\xef\xbb\xbf"):
        return raw_bytes[3:].decode("utf-8")
    if raw_bytes.startswith(b"\xff\xfe"):
        return raw_bytes[2:].decode("utf-16-le")
    if raw_bytes.startswith(b"\xfe\xff"):
        return raw_bytes[2:].decode("utf-16-be")
    try:
        return raw_bytes.decode("utf-8")
    except UnicodeDecodeError:
        return raw_bytes.decode("cp1252")


def validate_subtitle_bytes(raw_bytes: bytes, filename: str | None, max_bytes: int) -> ValidatedSubtitle:
    if not raw_bytes:
        raise ValueError("Subtitle file is empty.")
    if len(raw_bytes) > max_bytes:
        raise ValueError(f"Subtitle file exceeds {max_bytes // (1024 * 1024)} MB limit.")

    text = decode_to_utf8(raw_bytes).replace("\r\n", "\n").replace("\r", "\n").lstrip("\ufeff")
    ext = (filename or "").rsplit(".", 1)[-1].lower() if filename and "." in filename else ""

    if text.lstrip().upper().startswith("WEBVTT") or ext == "vtt":
        fmt = "vtt"
        if not VTT_TIMING_RE.search(text):
            raise ValueError("WebVTT file contains no valid timed cues.")
    elif ext == "srt" or SRT_TIMING_RE.search(text):
        fmt = "srt"
        if not SRT_TIMING_RE.search(text):
            raise ValueError("SRT file contains no valid timed cues.")
    else:
        raise ValueError("Unsupported subtitle format. Only .srt and .vtt are allowed.")

    utf8_bytes = text.encode("utf-8")
    sha = hashlib.sha256(utf8_bytes).hexdigest()
    return ValidatedSubtitle(format=fmt, utf8_bytes=utf8_bytes, sha256=sha)

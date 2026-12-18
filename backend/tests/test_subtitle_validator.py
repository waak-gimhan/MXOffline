import pytest

from app.services.subtitle_validator import normalize_title, validate_subtitle_bytes


def test_validate_valid_srt_and_vtt():
    srt = b"1\r\n00:00:01,000 --> 00:00:03,000\r\nHello\r\n"
    res = validate_subtitle_bytes(srt, "movie.srt", max_bytes=1024 * 1024)
    assert res.format == "srt"
    assert b"00:00:01,000 --> 00:00:03,000" in res.utf8_bytes
    assert len(res.sha256) == 64

    vtt = b"WEBVTT\n\n00:01.000 --> 00:04.000\nWorld\n"
    res_vtt = validate_subtitle_bytes(vtt, "movie.vtt", max_bytes=1024 * 1024)
    assert res_vtt.format == "vtt"


def test_rejects_invalid_and_oversized_subtitles():
    with pytest.raises(ValueError, match="empty"):
        validate_subtitle_bytes(b"", "empty.srt", max_bytes=1024)

    with pytest.raises(ValueError, match="limit"):
        validate_subtitle_bytes(b"a" * 2048, "big.srt", max_bytes=1024)

    with pytest.raises(ValueError, match="Unsupported|valid"):
        validate_subtitle_bytes(b"not a subtitle file", "bad.exe", max_bytes=1024)


def test_normalize_title():
    assert normalize_title("The.Expanse (2015)!") == "the expanse 2015"

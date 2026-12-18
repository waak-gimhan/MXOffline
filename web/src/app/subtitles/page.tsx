"use client";

import { FormEvent, useEffect, useState } from "react";
import { Download, Search, Upload } from "lucide-react";
import {
  getSubtitleDownloadUrl,
  getStoredTokens,
  searchSubtitles,
  SubtitleItem,
  uploadSubtitle,
} from "@/lib/api";

export default function SubtitlesPage() {
  const [query, setQuery] = useState("");
  const [mediaType, setMediaType] = useState("");
  const [languageCode, setLanguageCode] = useState("");
  const [items, setItems] = useState<SubtitleItem[]>([]);
  const [total, setTotal] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [uploadTitle, setUploadTitle] = useState("");
  const [uploadType, setUploadType] = useState<"movie" | "episode">("movie");
  const [uploadLangCode, setUploadLangCode] = useState("en");
  const [uploadLangLabel, setUploadLangLabel] = useState("English");
  const [uploadSeason, setUploadSeason] = useState("");
  const [uploadEpisode, setUploadEpisode] = useState("");
  const [uploadLicense, setUploadLicense] = useState("CC-BY-4.0");
  const [uploadAttribution, setUploadAttribution] = useState("");
  const [uploadFile, setUploadFile] = useState<File | null>(null);
  const [uploadStatus, setUploadStatus] = useState<string | null>(null);

  async function runSearch(e?: FormEvent) {
    e?.preventDefault();
    setLoading(true);
    setError(null);
    try {
      const res = await searchSubtitles({
        q: query.trim() || undefined,
        media_type: mediaType || undefined,
        language_code: languageCode || undefined,
      });
      setItems(res.items);
      setTotal(res.total);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load subtitles.");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void runSearch();
  }, []);

  async function handleUpload(e: FormEvent) {
    e.preventDefault();
    setUploadStatus(null);
    if (!getStoredTokens()) {
      setUploadStatus("Please sign in on the Account & Watchlist page before uploading subtitles.");
      return;
    }
    if (!uploadFile) {
      setUploadStatus("Select a .srt or .vtt file first.");
      return;
    }
    const form = new FormData();
    form.append("title", uploadTitle.trim());
    form.append("media_type", uploadType);
    form.append("language_code", uploadLangCode.trim());
    form.append("language_label", uploadLangLabel.trim());
    form.append("license_type", uploadLicense.trim());
    if (uploadAttribution.trim()) form.append("attribution", uploadAttribution.trim());
    if (uploadType === "episode" && uploadSeason) form.append("season_number", uploadSeason);
    if (uploadType === "episode" && uploadEpisode) form.append("episode_number", uploadEpisode);
    form.append("file", uploadFile);

    try {
      await uploadSubtitle(form);
      setUploadStatus("Subtitle validated and published!");
      setUploadTitle("");
      setUploadFile(null);
      await runSearch();
    } catch (err) {
      setUploadStatus(err instanceof Error ? err.message : "Upload failed.");
    }
  }

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-3xl font-bold text-white">Subtitle Discovery</h1>
        <p className="mt-1 text-sm text-slate-300">
          Search validated SRT and WebVTT files or contribute licensed subtitles for the Android app.
        </p>
      </div>

      <form
        onSubmit={runSearch}
        className="grid gap-3 rounded-2xl border border-slate-800 bg-surface p-4 sm:grid-cols-4"
      >
        <input
          type="text"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Movie or TV series title..."
          className="rounded-xl border border-slate-700 bg-canvas px-3 py-2 text-sm text-white outline-none focus:border-accent sm:col-span-2"
        />
        <select
          value={mediaType}
          onChange={(e) => setMediaType(e.target.value)}
          className="rounded-xl border border-slate-700 bg-canvas px-3 py-2 text-sm text-white outline-none focus:border-accent"
        >
          <option value="">All types</option>
          <option value="movie">Movies</option>
          <option value="episode">TV Episodes</option>
        </select>
        <div className="flex gap-2">
          <input
            type="text"
            value={languageCode}
            onChange={(e) => setLanguageCode(e.target.value)}
            placeholder="Lang (en, es)"
            className="w-full rounded-xl border border-slate-700 bg-canvas px-3 py-2 text-sm text-white outline-none focus:border-accent"
          />
          <button
            type="submit"
            className="inline-flex items-center gap-1.5 rounded-xl bg-accent px-4 py-2 text-sm font-semibold text-slate-950 hover:bg-sky-300"
          >
            <Search className="h-4 w-4" />
            Search
          </button>
        </div>
      </form>

      {error && (
        <div className="rounded-xl border border-red-500/40 bg-red-950/40 p-4 text-sm text-red-200">
          {error}
        </div>
      )}

      <div className="space-y-3">
        <div className="text-sm text-slate-400">
          {loading ? "Searching catalog..." : `${total} subtitle${total === 1 ? "" : "s"} found`}
        </div>
        {items.map((sub) => (
          <div
            key={sub.id}
            className="flex flex-col justify-between gap-4 rounded-2xl border border-slate-800 bg-surface p-4 sm:flex-row sm:items-center"
          >
            <div className="space-y-1">
              <div className="flex flex-wrap items-center gap-2">
                <h2 className="text-base font-semibold text-white">{sub.title}</h2>
                {sub.season_number != null && sub.episode_number != null && (
                  <span className="rounded-md bg-surfaceAlt px-2 py-0.5 text-xs text-accent">
                    S{String(sub.season_number).padStart(2, "0")}E
                    {String(sub.episode_number).padStart(2, "0")}
                  </span>
                )}
                <span className="rounded-md bg-slate-800 px-2 py-0.5 text-xs uppercase text-slate-200">
                  {sub.language_label} ({sub.language_code}) • {sub.format}
                </span>
              </div>
              <p className="text-xs text-slate-400">
                License: {sub.license_type}
                {sub.attribution ? ` • ${sub.attribution}` : ""} • Downloads: {sub.download_count}
              </p>
            </div>
            <a
              href={getSubtitleDownloadUrl(sub.id)}
              className="inline-flex items-center justify-center gap-2 rounded-xl border border-accent/50 bg-accent/15 px-4 py-2 text-sm font-medium text-accent transition hover:bg-accent/25"
            >
              <Download className="h-4 w-4" />
              Download .{sub.format}
            </a>
          </div>
        ))}
      </div>

      <form onSubmit={handleUpload} className="space-y-4 rounded-2xl border border-slate-800 bg-surface p-6">
        <div className="flex items-center gap-2 text-lg font-semibold text-white">
          <Upload className="h-5 w-5 text-accent" />
          <h2>Upload Licensed Subtitle (.srt / .vtt)</h2>
        </div>
        <div className="grid gap-3 sm:grid-cols-2">
          <input
            required
            type="text"
            value={uploadTitle}
            onChange={(e) => setUploadTitle(e.target.value)}
            placeholder="Movie or Series Title"
            className="rounded-xl border border-slate-700 bg-canvas px-3 py-2 text-sm text-white"
          />
          <select
            value={uploadType}
            onChange={(e) => setUploadType(e.target.value as "movie" | "episode")}
            className="rounded-xl border border-slate-700 bg-canvas px-3 py-2 text-sm text-white"
          >
            <option value="movie">Movie</option>
            <option value="episode">TV Episode</option>
          </select>
          <input
            required
            type="text"
            value={uploadLangCode}
            onChange={(e) => setUploadLangCode(e.target.value)}
            placeholder="Language code (e.g. en)"
            className="rounded-xl border border-slate-700 bg-canvas px-3 py-2 text-sm text-white"
          />
          <input
            required
            type="text"
            value={uploadLangLabel}
            onChange={(e) => setUploadLangLabel(e.target.value)}
            placeholder="Language label (e.g. English)"
            className="rounded-xl border border-slate-700 bg-canvas px-3 py-2 text-sm text-white"
          />
          {uploadType === "episode" && (
            <>
              <input
                type="number"
                min={1}
                value={uploadSeason}
                onChange={(e) => setUploadSeason(e.target.value)}
                placeholder="Season number"
                className="rounded-xl border border-slate-700 bg-canvas px-3 py-2 text-sm text-white"
              />
              <input
                type="number"
                min={1}
                value={uploadEpisode}
                onChange={(e) => setUploadEpisode(e.target.value)}
                placeholder="Episode number"
                className="rounded-xl border border-slate-700 bg-canvas px-3 py-2 text-sm text-white"
              />
            </>
          )}
          <input
            required
            type="text"
            value={uploadLicense}
            onChange={(e) => setUploadLicense(e.target.value)}
            placeholder="License (e.g. CC-BY-4.0, CC0)"
            className="rounded-xl border border-slate-700 bg-canvas px-3 py-2 text-sm text-white"
          />
          <input
            type="text"
            value={uploadAttribution}
            onChange={(e) => setUploadAttribution(e.target.value)}
            placeholder="Attribution (optional)"
            className="rounded-xl border border-slate-700 bg-canvas px-3 py-2 text-sm text-white"
          />
        </div>
        <input
          type="file"
          accept=".srt,.vtt,text/vtt,application/x-subrip"
          onChange={(e) => setUploadFile(e.target.files?.[0] ?? null)}
          className="block text-sm text-slate-300"
        />
        <div className="flex items-center gap-4">
          <button
            type="submit"
            className="rounded-xl bg-accent px-5 py-2.5 text-sm font-semibold text-slate-950 hover:bg-sky-300"
          >
            Validate &amp; Upload
          </button>
          {uploadStatus && <span className="text-sm text-slate-200">{uploadStatus}</span>}
        </div>
      </form>
    </div>
  );
}

"use client";

import { FormEvent, useEffect, useState } from "react";
import { Search, Tv } from "lucide-react";
import { getSeriesDetail, listSeries, SeriesDetail, SeriesSummary } from "@/lib/api";

export default function SeriesCatalogPage() {
  const [query, setQuery] = useState("");
  const [seriesList, setSeriesList] = useState<SeriesSummary[]>([]);
  const [selected, setSelected] = useState<SeriesDetail | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function load(q = "") {
    setError(null);
    try {
      const items = await listSeries(q);
      setSeriesList(items);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load series metadata.");
    }
  }

  useEffect(() => {
    void load();
  }, []);

  async function handleSearch(e: FormEvent) {
    e.preventDefault();
    await load(query.trim());
  }

  async function openDetail(id: number) {
    try {
      setSelected(await getSeriesDetail(id));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not load episode metadata.");
    }
  }

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-3xl font-bold text-white">TV Series Metadata</h1>
        <p className="mt-1 text-sm text-slate-300">
          Browse series and episode guides that help match your offline media folders.
        </p>
      </div>

      <form onSubmit={handleSearch} className="flex gap-2">
        <input
          type="text"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Search series..."
          className="flex-1 rounded-xl border border-slate-700 bg-surface px-4 py-2.5 text-sm text-white outline-none focus:border-accent"
        />
        <button
          type="submit"
          className="inline-flex items-center gap-1.5 rounded-xl bg-accent px-4 py-2.5 text-sm font-semibold text-slate-950 hover:bg-sky-300"
        >
          <Search className="h-4 w-4" />
          Search
        </button>
      </form>

      {error && (
        <div className="rounded-xl border border-red-500/40 bg-red-950/40 p-4 text-sm text-red-200">
          {error}
        </div>
      )}

      <div className="grid gap-6 md:grid-cols-2">
        <div className="space-y-3">
          {seriesList.length === 0 && (
            <div className="rounded-2xl border border-slate-800 bg-surface p-6 text-sm text-slate-400">
              No series entries matched your search.
            </div>
          )}
          {seriesList.map((series) => (
            <button
              key={series.id}
              onClick={() => void openDetail(series.id)}
              className="w-full rounded-2xl border border-slate-800 bg-surface p-4 text-left transition hover:border-accent/60"
            >
              <div className="flex items-center gap-2 text-white">
                <Tv className="h-4 w-4 text-accent" />
                <span className="font-semibold">{series.title}</span>
                {series.year && <span className="text-xs text-slate-400">({series.year})</span>}
              </div>
              {series.overview && (
                <p className="mt-2 line-clamp-2 text-sm text-slate-300">{series.overview}</p>
              )}
            </button>
          ))}
        </div>

        <div className="rounded-2xl border border-slate-800 bg-surface p-6">
          {selected ? (
            <div className="space-y-4">
              <h2 className="text-xl font-semibold text-white">
                {selected.title} {selected.year ? `(${selected.year})` : ""}
              </h2>
              {selected.overview && <p className="text-sm text-slate-300">{selected.overview}</p>}
              <div className="space-y-2 pt-2">
                <h3 className="text-xs font-semibold uppercase tracking-wider text-accent">
                  Episodes ({selected.episodes.length})
                </h3>
                {selected.episodes.map((ep) => (
                  <div key={ep.id} className="rounded-xl bg-surfaceAlt p-3">
                    <div className="text-sm font-medium text-white">
                      S{String(ep.season_number).padStart(2, "0")}E
                      {String(ep.episode_number).padStart(2, "0")} • {ep.title}
                    </div>
                    {ep.overview && <p className="mt-1 text-xs text-slate-300">{ep.overview}</p>}
                  </div>
                ))}
              </div>
            </div>
          ) : (
            <p className="text-sm text-slate-400">Select a TV series to inspect its seasons and episodes.</p>
          )}
        </div>
      </div>
    </div>
  );
}

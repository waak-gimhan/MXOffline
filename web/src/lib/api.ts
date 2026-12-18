export const API_BASE_URL =
  process.env.NEXT_PUBLIC_API_BASE_URL?.replace(/\/$/, "") || "http://localhost:8000";

export interface UserProfile {
  id: string;
  email: string;
  display_name: string;
  created_at: string;
}

export interface TokenPairResponse {
  access_token: string;
  refresh_token: string;
  token_type: string;
  user: UserProfile;
}

export interface SubtitleItem {
  id: string;
  media_type: string;
  title: string;
  series_id: number | null;
  season_number: number | null;
  episode_number: number | null;
  language_code: string;
  language_label: string;
  format: string;
  sha256: string;
  license_type: string;
  attribution: string | null;
  download_count: number;
  created_at: string;
}

export interface SubtitleSearchResponse {
  total: number;
  items: SubtitleItem[];
}

export interface EpisodeMetadata {
  id: number;
  season_number: number;
  episode_number: number;
  title: string;
  overview: string | null;
}

export interface SeriesSummary {
  id: number;
  title: string;
  year: number | null;
  overview: string | null;
  poster_url: string | null;
  imdb_id: string | null;
}

export interface SeriesDetail extends SeriesSummary {
  episodes: EpisodeMetadata[];
}

export interface WatchlistItem {
  id: number;
  title: string;
  media_type: string;
  status: string;
  series_id: number | null;
  updated_at: string;
}

const TOKEN_STORAGE_KEY = "mx_offline_tokens";

export function getStoredTokens(): TokenPairResponse | null {
  if (typeof window === "undefined") return null;
  const raw = window.localStorage.getItem(TOKEN_STORAGE_KEY);
  if (!raw) return null;
  try {
    return JSON.parse(raw) as TokenPairResponse;
  } catch {
    return null;
  }
}

export function setStoredTokens(tokens: TokenPairResponse | null): void {
  if (typeof window === "undefined") return;
  if (tokens) {
    window.localStorage.setItem(TOKEN_STORAGE_KEY, JSON.stringify(tokens));
  } else {
    window.localStorage.removeItem(TOKEN_STORAGE_KEY);
  }
}

async function apiFetch<T>(path: string, init: RequestInit = {}): Promise<T> {
  const tokens = getStoredTokens();
  const headers = new Headers(init.headers);
  if (tokens?.access_token && !headers.has("Authorization")) {
    headers.set("Authorization", `Bearer ${tokens.access_token}`);
  }
  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...init,
    headers,
    cache: "no-store",
  });
  if (!response.ok) {
    const errBody = await response.json().catch(() => ({}));
    throw new Error(errBody.detail || `Request failed (${response.status})`);
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}

export async function searchSubtitles(params: {
  q?: string;
  media_type?: string;
  season?: string;
  episode?: string;
  language_code?: string;
}): Promise<SubtitleSearchResponse> {
  const qs = new URLSearchParams();
  if (params.q) qs.set("q", params.q);
  if (params.media_type) qs.set("media_type", params.media_type);
  if (params.season) qs.set("season", params.season);
  if (params.episode) qs.set("episode", params.episode);
  if (params.language_code) qs.set("language_code", params.language_code);
  return apiFetch<SubtitleSearchResponse>(`/api/v1/subtitles/search?${qs.toString()}`);
}

export function getSubtitleDownloadUrl(subtitleId: string): string {
  return `${API_BASE_URL}/api/v1/subtitles/${encodeURIComponent(subtitleId)}/download`;
}

export async function uploadSubtitle(formData: FormData): Promise<SubtitleItem> {
  return apiFetch<SubtitleItem>("/api/v1/subtitles", {
    method: "POST",
    body: formData,
  });
}

export async function listSeries(q = ""): Promise<SeriesSummary[]> {
  const qs = q ? `?q=${encodeURIComponent(q)}` : "";
  return apiFetch<SeriesSummary[]>(`/api/v1/metadata/series${qs}`);
}

export async function getSeriesDetail(seriesId: number): Promise<SeriesDetail> {
  return apiFetch<SeriesDetail>(`/api/v1/metadata/series/${seriesId}`);
}

export async function registerUser(email: string, password: string, displayName: string): Promise<TokenPairResponse> {
  const res = await apiFetch<TokenPairResponse>("/api/v1/auth/register", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email, password, display_name: displayName }),
  });
  setStoredTokens(res);
  return res;
}

export async function loginUser(email: string, password: string): Promise<TokenPairResponse> {
  const res = await apiFetch<TokenPairResponse>("/api/v1/auth/login", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email, password }),
  });
  setStoredTokens(res);
  return res;
}

export async function logoutUser(): Promise<void> {
  const tokens = getStoredTokens();
  if (tokens?.refresh_token) {
    await apiFetch<void>("/api/v1/auth/logout", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ refresh_token: tokens.refresh_token }),
    }).catch(() => undefined);
  }
  setStoredTokens(null);
}

export async function fetchWatchlist(): Promise<WatchlistItem[]> {
  return apiFetch<WatchlistItem[]>("/api/v1/watchlist");
}

export async function upsertWatchlistItem(payload: {
  title: string;
  media_type: "movie" | "series";
  status: "watching" | "completed" | "plan_to_watch";
}): Promise<WatchlistItem> {
  return apiFetch<WatchlistItem>("/api/v1/watchlist", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(payload),
  });
}

export async function deleteWatchlistItem(id: number): Promise<void> {
  return apiFetch<void>(`/api/v1/watchlist/${id}`, { method: "DELETE" });
}

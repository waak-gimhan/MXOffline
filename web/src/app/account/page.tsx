"use client";

import { FormEvent, useEffect, useState } from "react";
import { LogOut, Plus, Trash2 } from "lucide-react";
import {
  deleteWatchlistItem,
  fetchWatchlist,
  getStoredTokens,
  loginUser,
  logoutUser,
  registerUser,
  upsertWatchlistItem,
  UserProfile,
  WatchlistItem,
} from "@/lib/api";

export default function AccountWatchlistPage() {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [mode, setMode] = useState<"login" | "register">("login");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [authError, setAuthError] = useState<string | null>(null);

  const [watchlist, setWatchlist] = useState<WatchlistItem[]>([]);
  const [newTitle, setNewTitle] = useState("");
  const [newType, setNewType] = useState<"movie" | "series">("movie");
  const [newStatus, setNewStatus] = useState<"watching" | "completed" | "plan_to_watch">("watching");

  async function refreshWatchlist() {
    try {
      setWatchlist(await fetchWatchlist());
    } catch {
      setWatchlist([]);
    }
  }

  useEffect(() => {
    const tokens = getStoredTokens();
    if (tokens?.user) {
      setUser(tokens.user);
      void refreshWatchlist();
    }
  }, []);

  async function handleAuth(e: FormEvent) {
    e.preventDefault();
    setAuthError(null);
    try {
      const res =
        mode === "login"
          ? await loginUser(email, password)
          : await registerUser(email, password, displayName);
      setUser(res.user);
      await refreshWatchlist();
    } catch (err) {
      setAuthError(err instanceof Error ? err.message : "Authentication failed.");
    }
  }

  async function handleAddWatchlist(e: FormEvent) {
    e.preventDefault();
    if (!newTitle.trim()) return;
    await upsertWatchlistItem({
      title: newTitle.trim(),
      media_type: newType,
      status: newStatus,
    });
    setNewTitle("");
    await refreshWatchlist();
  }

  async function handleLogout() {
    await logoutUser();
    setUser(null);
    setWatchlist([]);
  }

  if (!user) {
    return (
      <div className="mx-auto max-w-md space-y-6 rounded-2xl border border-slate-800 bg-surface p-6">
        <div className="flex gap-2">
          <button
            type="button"
            onClick={() => setMode("login")}
            className={`flex-1 rounded-xl py-2 text-sm font-semibold ${
              mode === "login" ? "bg-accent text-slate-950" : "bg-surfaceAlt text-slate-300"
            }`}
          >
            Sign In
          </button>
          <button
            type="button"
            onClick={() => setMode("register")}
            className={`flex-1 rounded-xl py-2 text-sm font-semibold ${
              mode === "register" ? "bg-accent text-slate-950" : "bg-surfaceAlt text-slate-300"
            }`}
          >
            Create Account
          </button>
        </div>

        <form onSubmit={handleAuth} className="space-y-3">
          {mode === "register" && (
            <input
              required
              type="text"
              value={displayName}
              onChange={(e) => setDisplayName(e.target.value)}
              placeholder="Display name"
              className="w-full rounded-xl border border-slate-700 bg-canvas px-3 py-2.5 text-sm text-white"
            />
          )}
          <input
            required
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="Email"
            className="w-full rounded-xl border border-slate-700 bg-canvas px-3 py-2.5 text-sm text-white"
          />
          <input
            required
            type="password"
            minLength={8}
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            placeholder="Password (min 8 chars)"
            className="w-full rounded-xl border border-slate-700 bg-canvas px-3 py-2.5 text-sm text-white"
          />
          {authError && <p className="text-xs text-red-400">{authError}</p>}
          <button
            type="submit"
            className="w-full rounded-xl bg-accent py-2.5 text-sm font-semibold text-slate-950 hover:bg-sky-300"
          >
            {mode === "login" ? "Sign In" : "Register"}
          </button>
        </form>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-800 bg-surface p-6">
        <div>
          <h1 className="text-2xl font-bold text-white">{user.display_name}</h1>
          <p className="text-sm text-slate-400">{user.email}</p>
        </div>
        <button
          onClick={() => void handleLogout()}
          className="inline-flex items-center gap-2 rounded-xl border border-slate-700 px-4 py-2 text-sm text-slate-200 hover:border-slate-500"
        >
          <LogOut className="h-4 w-4" />
          Sign Out
        </button>
      </div>

      <form onSubmit={handleAddWatchlist} className="grid gap-3 rounded-2xl border border-slate-800 bg-surface p-4 sm:grid-cols-4">
        <input
          required
          type="text"
          value={newTitle}
          onChange={(e) => setNewTitle(e.target.value)}
          placeholder="Add movie or series to watchlist..."
          className="rounded-xl border border-slate-700 bg-canvas px-3 py-2 text-sm text-white sm:col-span-2"
        />
        <select
          value={newType}
          onChange={(e) => setNewType(e.target.value as "movie" | "series")}
          className="rounded-xl border border-slate-700 bg-canvas px-3 py-2 text-sm text-white"
        >
          <option value="movie">Movie</option>
          <option value="series">TV Series</option>
        </select>
        <div className="flex gap-2">
          <select
            value={newStatus}
            onChange={(e) => setNewStatus(e.target.value as "watching" | "completed" | "plan_to_watch")}
            className="w-full rounded-xl border border-slate-700 bg-canvas px-3 py-2 text-sm text-white"
          >
            <option value="watching">Watching</option>
            <option value="plan_to_watch">Plan to Watch</option>
            <option value="completed">Completed</option>
          </select>
          <button
            type="submit"
            className="inline-flex items-center gap-1 rounded-xl bg-accent px-4 py-2 text-sm font-semibold text-slate-950"
          >
            <Plus className="h-4 w-4" />
            Save
          </button>
        </div>
      </form>

      <div className="space-y-3">
        <h2 className="text-lg font-semibold text-white">Synced Watchlist ({watchlist.length})</h2>
        {watchlist.map((item) => (
          <div
            key={item.id}
            className="flex items-center justify-between rounded-2xl border border-slate-800 bg-surface p-4"
          >
            <div>
              <div className="font-medium text-white">{item.title}</div>
              <div className="text-xs uppercase text-slate-400">
                {item.media_type} • {item.status.replaceAll("_", " ")}
              </div>
            </div>
            <button
              onClick={async () => {
                await deleteWatchlistItem(item.id);
                await refreshWatchlist();
              }}
              className="rounded-lg p-2 text-slate-400 hover:bg-surfaceAlt hover:text-red-400"
              aria-label="Remove item"
            >
              <Trash2 className="h-4 w-4" />
            </button>
          </div>
        ))}
      </div>
    </div>
  );
}

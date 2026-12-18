import Link from "next/link";
import { ShieldCheck, Subtitles, Tv, Smartphone, ArrowRight } from "lucide-react";

const FEATURES = [
  {
    icon: Smartphone,
    title: "100% Offline Android Playback",
    description:
      "Media3 ExoPlayer with FFmpeg software decoders plays MP4, MKV, AVI, MOV, and WebM directly from SAF-granted folders without internet.",
  },
  {
    icon: Subtitles,
    title: "Validated Subtitle Discovery",
    description:
      "Search and download verified .srt and .vtt subtitles directly from the Android player with live ±ms timing synchronization.",
  },
  {
    icon: Tv,
    title: "Series & Episode Organization",
    description:
      "Automatically organizes local files into Series → Season → Episode while keeping full manual metadata editing.",
  },
  {
    icon: ShieldCheck,
    title: "Private by Design",
    description:
      "Your personal video files stay strictly on your device. This companion portal only serves subtitle files, series metadata, and optional watchlist sync.",
  },
];

export default function HomePage() {
  return (
    <div className="space-y-12">
      <section className="rounded-2xl border border-slate-800 bg-gradient-to-br from-surface to-surfaceAlt p-8 sm:p-12">
        <div className="max-w-3xl space-y-5">
          <span className="inline-flex items-center rounded-full bg-accent/15 px-3 py-1 text-xs font-semibold text-accent">
            Companion Portal &amp; Subtitle Hub
          </span>
          <h1 className="text-3xl font-bold tracking-tight text-white sm:text-5xl">
            Personal Offline Media Player, Built for Real Collections
          </h1>
          <p className="text-base text-slate-300 sm:text-lg">
            Discover clean SRT and WebVTT subtitles, explore TV series episode guides, and sync your personal watchlist across devices — while keeping every local video file private and offline on Android.
          </p>
          <div className="flex flex-wrap gap-3 pt-2">
            <Link
              href="/subtitles"
              className="inline-flex items-center gap-2 rounded-xl bg-accent px-5 py-3 text-sm font-semibold text-slate-950 transition hover:bg-sky-300"
            >
              Browse Subtitles
              <ArrowRight className="h-4 w-4" />
            </Link>
            <Link
              href="/docs"
              className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-canvas/70 px-5 py-3 text-sm font-semibold text-white transition hover:border-slate-500"
            >
              Setup &amp; API Docs
            </Link>
          </div>
        </div>
      </section>

      <section className="grid gap-5 sm:grid-cols-2">
        {FEATURES.map(({ icon: Icon, title, description }) => (
          <div key={title} className="rounded-2xl border border-slate-800 bg-surface p-6">
            <div className="mb-3 inline-flex rounded-xl bg-accent/15 p-2.5 text-accent">
              <Icon className="h-5 w-5" />
            </div>
            <h2 className="text-lg font-semibold text-white">{title}</h2>
            <p className="mt-2 text-sm leading-relaxed text-slate-300">{description}</p>
          </div>
        ))}
      </section>
    </div>
  );
}

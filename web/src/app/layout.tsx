import type { Metadata } from "next";
import "./globals.css";
import { Navbar } from "@/components/Navbar";

export const metadata: Metadata = {
  title: "MX Offline — Companion Portal",
  description:
    "Discover validated SRT/WebVTT subtitles, browse series metadata, and synchronize your personal watchlist without uploading local videos.",
  manifest: "/manifest.webmanifest",
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en" className="dark">
      <body className="min-h-screen bg-canvas text-slate-100 antialiased">
        <Navbar />
        <main className="mx-auto max-w-6xl px-4 py-8">{children}</main>
        <footer className="border-t border-slate-800/80 py-6 text-center text-xs text-slate-400">
          MX Offline Media Player Companion • Offline-first playback • Personal video files never leave your Android device.
        </footer>
      </body>
    </html>
  );
}

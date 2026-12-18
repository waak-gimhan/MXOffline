"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { Film, BookOpen, Subtitles, Tv, UserCircle2 } from "lucide-react";

const LINKS = [
  { href: "/", label: "Home", icon: Film },
  { href: "/subtitles", label: "Subtitles", icon: Subtitles },
  { href: "/series", label: "Series", icon: Tv },
  { href: "/account", label: "Account & Watchlist", icon: UserCircle2 },
  { href: "/docs", label: "Docs & Support", icon: BookOpen },
];

export function Navbar() {
  const pathname = usePathname();

  return (
    <header className="sticky top-0 z-40 border-b border-slate-800/80 bg-canvas/90 backdrop-blur">
      <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-4 px-4 py-3">
        <Link href="/" className="flex items-center gap-2.5 text-lg font-semibold tracking-tight text-white">
          <span className="inline-flex h-8 w-8 items-center justify-center rounded-lg bg-accent/20 text-accent font-bold">
            MX
          </span>
          <span>MX Offline</span>
        </Link>

        <nav className="flex flex-wrap items-center gap-1.5 sm:gap-2">
          {LINKS.map(({ href, label, icon: Icon }) => {
            const active = pathname === href;
            return (
              <Link
                key={href}
                href={href}
                className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-sm font-medium transition ${
                  active
                    ? "bg-accent/20 text-accent"
                    : "text-slate-300 hover:bg-surfaceAlt hover:text-white"
                }`}
              >
                <Icon className="h-4 w-4" />
                <span>{label}</span>
              </Link>
            );
          })}
        </nav>
      </div>
    </header>
  );
}

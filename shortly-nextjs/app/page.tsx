"use client";

import { useEffect, useMemo, useState, type FormEvent } from "react";
import {
  Activity,
  ArrowRight,
  BarChart3,
  Check,
  CheckCircle2,
  Clock3,
  Copy,
  ExternalLink,
  Globe2,
  Link2,
  LoaderCircle,
  RefreshCw,
  ShieldCheck,
  Sparkles,
  Zap,
} from "lucide-react";

type ShortenResult = {
  shortCode: string;
  shortUrl: string;
  expiresAt: string | null;
};
type SavedLink = ShortenResult & { originalUrl: string; createdAt: string };
type Stats = Record<string, number>;

type ErrorPayload = {
  message?: string;
  detail?: string;
  error?: string;
  title?: string;
};
function getError(data: unknown, fallback: string) {
  if (typeof data === "object" && data !== null) {
    const error = data as ErrorPayload;
    return (
      error.detail || error.message || error.error || error.title || fallback
    );
  }
  return fallback;
}

function safeExternalUrl(raw: string): string | null {
  try {
    const url = new URL(raw);
    return url.protocol === "http:" || url.protocol === "https:"
      ? url.href
      : null;
  } catch {
    return null;
  }
}

export default function Home() {
  const [url, setUrl] = useState("");
  const [expiry, setExpiry] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [result, setResult] = useState<ShortenResult | null>(null);
  const [links, setLinks] = useState<SavedLink[]>([]);
  const [hydrated, setHydrated] = useState(false);
  const [copied, setCopied] = useState<string | null>(null);
  const [stats, setStats] = useState<Stats>({});
  const [statsLoading, setStatsLoading] = useState<string | null>(null);
  const [statsError, setStatsError] = useState<string | null>(null);
  const [backendUp, setBackendUp] = useState<boolean | null>(null);

  useEffect(() => {
    try {
      const saved = localStorage.getItem("shortly-recent-links");
      if (saved) {
        const parsed: unknown = JSON.parse(saved);
        if (Array.isArray(parsed)) {
          setLinks(
            parsed
              .filter(
                (item): item is SavedLink =>
                  typeof item === "object" &&
                  item !== null &&
                  typeof item.shortCode === "string" &&
                  typeof item.shortUrl === "string" &&
                  typeof item.originalUrl === "string"
              )
              .slice(0, 15)
          );
        }
      }
    } catch {
      /* invalid local storage */
    }
    setHydrated(true);
  }, []);

  useEffect(() => {
    if (hydrated) {
      try {
        localStorage.setItem("shortly-recent-links", JSON.stringify(links));
      } catch {
        /* storage unavailable */
      }
    }
  }, [links, hydrated]);

  useEffect(() => {
    fetch("/api/health", { cache: "no-store" })
      .then((response) => response.json())
      .then((data: { status?: string }) => setBackendUp(data.status === "UP"))
      .catch(() => setBackendUp(false));
  }, []);

  const totalKnownClicks = useMemo(
    () => Object.values(stats).reduce((a, b) => a + b, 0),
    [stats]
  );

  async function shorten(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    setError("");
    setResult(null);
    const normalized = url.trim();
    const destination = safeExternalUrl(normalized);
    if (!destination) {
      setError("Enter a valid http:// or https:// URL.");
      return;
    }
    if (destination.length > 2048) {
      setError("URL must be 2048 characters or shorter.");
      return;
    }
    let expiresAt: string | null = null;
    if (expiry) {
      const expiration = new Date(expiry);
      if (
        !Number.isFinite(expiration.getTime()) ||
        expiration.getTime() <= Date.now()
      ) {
        setError("Expiration must be a future date and time.");
        return;
      }
      expiresAt = expiration.toISOString();
    }

    setLoading(true);
    try {
      const response = await fetch("/api/shorten", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ originalUrl: destination, expiresAt }),
      });
      const data: unknown = await response.json();
      if (!response.ok)
        throw new Error(
          getError(data, `Request failed (HTTP ${response.status})`)
        );
      const created = data as ShortenResult;
      if (
        typeof created.shortCode !== "string" ||
        typeof created.shortUrl !== "string"
      ) {
        throw new Error("Unexpected response from the Spring Boot API.");
      }
      setResult(created);
      setLinks((previous) =>
        [
          {
            ...created,
            originalUrl: destination,
            createdAt: new Date().toISOString(),
          },
          ...previous.filter((item) => item.shortCode !== created.shortCode),
        ].slice(0, 15)
      );
      setUrl("");
      setExpiry("");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to shorten URL.");
    } finally {
      setLoading(false);
    }
  }

  async function copyLink(text: string) {
    try {
      await navigator.clipboard.writeText(text);
      setCopied(text);
      window.setTimeout(
        () => setCopied((current) => (current === text ? null : current)),
        1800
      );
    } catch {
      setError("Could not copy. Select the link and copy it manually.");
    }
  }

  async function refreshStats(shortCode: string) {
    setStatsLoading(shortCode);
    setStatsError(null);
    try {
      const response = await fetch(
        `/api/analytics/${encodeURIComponent(shortCode)}`,
        { cache: "no-store" }
      );
      const data: unknown = await response.json();
      if (!response.ok)
        throw new Error(getError(data, "Could not load analytics"));
      if (
        !data ||
        typeof data !== "object" ||
        !("totalClicks" in data) ||
        typeof data.totalClicks !== "number"
      ) {
        throw new Error("Unexpected analytics response");
      }
      setStats((previous) => ({
        ...previous,
        [shortCode]: data.totalClicks as number,
      }));
    } catch (err) {
      setStatsError(
        err instanceof Error ? err.message : "Unable to load analytics."
      );
    } finally {
      setStatsLoading(null);
    }
  }

  return (
    <main className="ambient min-h-screen">
      <div className="mx-auto max-w-6xl px-5 pb-16 sm:px-8">
        <header className="flex items-center justify-between border-b border-white/8 py-7">
          <div className="flex items-center gap-3">
            <div className="flex h-11 w-11 items-center justify-center rounded-2xl bg-gradient-to-br from-violet-500 to-blue-500 shadow-lg shadow-violet-500/20">
              <Link2 size={23} strokeWidth={2.6} />
            </div>
            <div>
              <div className="text-xl font-extrabold tracking-tight">
                shortly<span className="text-violet-400">.</span>
              </div>
              <div className="text-[10px] font-semibold tracking-[0.15em] text-slate-500">
                LINK MANAGEMENT
              </div>
            </div>
          </div>
          <div className="flex items-center gap-2 rounded-full border border-white/10 bg-white/4 px-3 py-2 text-xs text-slate-400">
            <span
              className={`h-2 w-2 rounded-full ${
                backendUp === null
                  ? "bg-amber-400"
                  : backendUp
                  ? "bg-emerald-400"
                  : "bg-rose-400"
              }`}
            />
            {backendUp === null
              ? "Checking API"
              : backendUp
              ? "API connected"
              : "API offline"}
          </div>
        </header>

        <section className="grid items-center gap-12 py-16 lg:grid-cols-[1.1fr_0.9fr] lg:py-20">
          <div>
            <div className="mb-6 inline-flex items-center gap-2 rounded-full border border-violet-400/25 bg-violet-400/10 px-4 py-2 text-xs font-semibold text-violet-200">
              <Sparkles size={14} /> Your links. Simplified.
            </div>
            <h1 className="max-w-2xl text-5xl leading-[1.09] font-bold tracking-[-0.045em] sm:text-6xl">
              Shorten links.
              <br />
              <span className="bg-gradient-to-r from-violet-300 via-indigo-300 to-blue-400 bg-clip-text text-transparent">
                Amplify your reach.
              </span>
            </h1>
            <p className="mt-6 max-w-xl text-base leading-8 text-slate-400">
              Create memorable, shareable links in seconds. Track clicks and
              manage your recent links from one clean workspace.
            </p>
            <div className="mt-8 flex flex-wrap gap-5 text-sm text-slate-400">
              <span className="flex items-center gap-2">
                <CheckCircle2 size={17} className="text-emerald-400" /> Fast
                redirects
              </span>
              <span className="flex items-center gap-2">
                <ShieldCheck size={17} className="text-emerald-400" /> Validated
                destinations
              </span>
              <span className="flex items-center gap-2">
                <BarChart3 size={17} className="text-emerald-400" /> Click
                analytics
              </span>
            </div>
          </div>

          <div className="glass rounded-[26px] p-6 shadow-2xl shadow-black/25 sm:p-8">
            <div className="mb-7 flex items-center gap-3">
              <div className="rounded-xl bg-violet-500/15 p-2.5 text-violet-300">
                <Link2 size={21} />
              </div>
              <div>
                <h2 className="text-xl font-semibold">Shorten a URL</h2>
                <p className="text-sm text-slate-500">
                  Your next great link starts here.
                </p>
              </div>
            </div>
            <form onSubmit={shorten} className="space-y-5">
              <div>
                <label
                  htmlFor="original-url"
                  className="mb-2 block text-sm font-medium text-slate-200"
                >
                  Destination URL
                </label>
                <div className="relative">
                  <Globe2
                    size={18}
                    className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-500"
                  />
                  <input
                    id="original-url"
                    className="field py-3.5 pr-4 pl-11 text-sm"
                    type="url"
                    placeholder="https://example.com/your-long-url"
                    value={url}
                    required
                    onChange={(e) => setUrl(e.target.value)}
                  />
                </div>
              </div>
              <div>
                <label
                  htmlFor="expiration"
                  className="mb-2 flex items-center gap-2 text-sm font-medium text-slate-200"
                >
                  <Clock3 size={16} className="text-slate-400" /> Expiration{" "}
                  <span className="font-normal text-slate-500">(optional)</span>
                </label>
                <input
                  id="expiration"
                  type="datetime-local"
                  className="field px-4 py-3.5 text-sm [color-scheme:dark]"
                  value={expiry}
                  onChange={(e) => setExpiry(e.target.value)}
                />
              </div>
              {error && (
                <div
                  role="alert"
                  className="rounded-xl border border-rose-400/20 bg-rose-500/10 p-3 text-sm text-rose-200"
                >
                  {error}
                </div>
              )}
              <button
                type="submit"
                disabled={loading}
                className="action-primary flex w-full items-center justify-center gap-2 rounded-xl px-5 py-3.5 text-sm font-bold text-white shadow-lg shadow-indigo-700/25 transition"
              >
                {loading ? (
                  <>
                    <LoaderCircle size={18} className="animate-spin" /> Creating
                    link...
                  </>
                ) : (
                  <>
                    <Zap size={18} fill="currentColor" /> Shorten URL{" "}
                    <ArrowRight size={18} />
                  </>
                )}
              </button>
            </form>
            {result && (
              <div className="mt-6 rounded-xl border border-emerald-400/25 bg-emerald-500/8 p-4">
                <div className="mb-2 flex items-center gap-2 text-sm font-semibold text-emerald-300">
                  <CheckCircle2 size={17} /> Your link is ready
                </div>
                <div className="flex items-center gap-2">
                  <a
                    className="min-w-0 flex-1 truncate text-sm text-violet-200 underline decoration-violet-300/40 underline-offset-4"
                    href={safeExternalUrl(result.shortCode) || "#"}
                    target="_blank"
                    rel="noopener noreferrer"
                  >
                    {result.shortCode}
                  </a>
                  <button
                    type="button"
                    className="rounded-lg border border-white/15 p-2 hover:bg-white/10"
                    title="Copy short link"
                    onClick={() => copyLink(result.shortCode)}
                  >
                    {copied === result.shortCode ? (
                      <Check size={17} />
                    ) : (
                      <Copy size={17} />
                    )}
                  </button>
                </div>
              </div>
            )}
          </div>
        </section>

        <section className="mb-8 grid gap-4 sm:grid-cols-3">
          {[
            {
              icon: Link2,
              title: String(links.length),
              caption: "Recent links",
              sub: "Stored on this browser",
            },
            {
              icon: Activity,
              title:
                Object.keys(stats).length > 0 ? String(totalKnownClicks) : "—",
              caption: "Clicks checked",
              sub: "For links refreshed this session",
            },
            {
              icon: ShieldCheck,
              title: "Protected",
              caption: "Rate limited",
              sub: "Redis + Spring Boot",
            },
          ].map(({ icon: Icon, title, caption, sub }) => (
            <div key={caption} className="glass rounded-2xl p-5">
              <div className="mb-4 inline-flex rounded-xl bg-violet-400/10 p-2.5 text-violet-300">
                <Icon size={20} />
              </div>
              <div className="text-2xl font-bold">{title}</div>
              <div className="mt-1 text-sm font-medium text-slate-200">
                {caption}
              </div>
              <div className="mt-1 text-xs text-slate-500">{sub}</div>
            </div>
          ))}
        </section>

        <section className="glass overflow-hidden rounded-[26px]">
          <div className="flex flex-wrap items-center justify-between gap-3 border-b border-white/9 px-6 py-5 sm:px-8">
            <div>
              <h2 className="text-xl font-semibold">Recent links</h2>
              <p className="mt-1 text-sm text-slate-500">
                Saved in this browser. Click refresh to view live analytics.
              </p>
            </div>
            <span className="rounded-full border border-white/10 px-3 py-1 text-xs text-slate-400">
              Last 15 links
            </span>
          </div>
          {statsError && (
            <p
              role="alert"
              className="mx-6 mt-5 rounded-lg border border-rose-400/20 bg-rose-500/10 p-3 text-sm text-rose-200 sm:mx-8"
            >
              {statsError}
            </p>
          )}
          {links.length === 0 ? (
            <div className="px-8 py-16 text-center">
              <div className="mx-auto mb-4 flex h-14 w-14 items-center justify-center rounded-2xl bg-violet-500/12 text-violet-300">
                <Link2 size={25} />
              </div>
              <h3 className="font-semibold">Your links will show up here</h3>
              <p className="mt-2 text-sm text-slate-500">
                Shorten your first URL to get started.
              </p>
            </div>
          ) : (
            <div className="divide-y divide-white/7">
              {links.map((link) => {
                const safeShort = safeExternalUrl(link.shortUrl);
                return (
                  <div
                    key={link.shortCode}
                    className="grid gap-3 px-6 py-5 transition hover:bg-white/2 sm:grid-cols-[1fr_auto] sm:items-center sm:px-8"
                  >
                    <div className="min-w-0">
                      <div className="flex items-center gap-2">
                        <span className="truncate text-sm font-semibold text-violet-200">
                          {link.shortUrl}
                        </span>
                        <span className="rounded bg-violet-400/10 px-1.5 py-0.5 text-[10px] font-semibold text-violet-300">
                          LIVE
                        </span>
                      </div>
                      <div className="mt-1 truncate text-xs text-slate-500">
                        {link.originalUrl}
                      </div>
                      <div className="mt-2 text-xs text-slate-600">
                        Created {new Date(link.createdAt).toLocaleDateString()}{" "}
                        {link.expiresAt
                          ? `· Expires ${new Date(
                              link.expiresAt
                            ).toLocaleDateString()}`
                          : "· No expiration"}
                      </div>
                    </div>
                    <div className="flex flex-wrap items-center gap-2">
                      <div className="mr-1 rounded-lg border border-white/8 px-3 py-2 text-sm font-semibold text-slate-200">
                        {stats[link.shortCode] ?? "—"}{" "}
                        <span className="text-xs font-normal text-slate-500">
                          clicks
                        </span>
                      </div>
                      <button
                        type="button"
                        onClick={() => refreshStats(link.shortCode)}
                        disabled={statsLoading === link.shortCode}
                        aria-label={`Refresh analytics for ${link.shortCode}`}
                        title="Refresh clicks"
                        className="rounded-lg border border-white/10 p-2.5 text-slate-300 hover:bg-white/10 disabled:opacity-50"
                      >
                        <RefreshCw
                          size={16}
                          className={
                            statsLoading === link.shortCode
                              ? "animate-spin"
                              : ""
                          }
                        />
                      </button>
                      <button
                        type="button"
                        onClick={() => copyLink(link.shortUrl)}
                        aria-label={`Copy ${link.shortCode}`}
                        title="Copy link"
                        className="rounded-lg border border-white/10 p-2.5 text-slate-300 hover:bg-white/10"
                      >
                        {copied === link.shortUrl ? (
                          <Check size={16} />
                        ) : (
                          <Copy size={16} />
                        )}
                      </button>
                      {safeShort && (
                        <a
                          href={safeShort}
                          target="_blank"
                          rel="noopener noreferrer"
                          title="Open short link"
                          aria-label={`Open ${link.shortCode}`}
                          className="rounded-lg border border-white/10 p-2.5 text-slate-300 hover:bg-white/10"
                        >
                          <ExternalLink size={16} />
                        </a>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </section>
        <footer className="flex flex-wrap justify-between gap-3 py-8 text-xs text-slate-600">
          <span>Shortly · Next.js + TypeScript + Spring Boot</span>
          <span>Powered by PostgreSQL · Redis · Kafka</span>
        </footer>
      </div>
    </main>
  );
}

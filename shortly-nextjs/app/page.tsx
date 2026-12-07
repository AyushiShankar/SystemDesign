"use client";

import { FormEvent, useState } from "react";
import { Check, Copy, Link2, Sparkles } from "lucide-react";

import { useLinks } from "@/app/providers/LinksProvider";
import type { ShortenResponse, ShortLink } from "@/app/types";

export default function HomePage() {
  const { addLink } = useLinks();

  const [originalUrl, setOriginalUrl] = useState("");
  const [expiresAt, setExpiresAt] = useState("");

  const [result, setResult] = useState<ShortenResponse | null>(null);

  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const [copied, setCopied] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();

    setError("");
    setResult(null);

    let parsedUrl: URL;

    try {
      parsedUrl = new URL(originalUrl.trim());

      if (!["http:", "https:"].includes(parsedUrl.protocol)) {
        throw new Error();
      }
    } catch {
      setError("Enter a valid URL beginning with http:// or https://.");
      return;
    }

    if (expiresAt && new Date(expiresAt).getTime() <= Date.now()) {
      setError("Expiry date must be in the future.");
      return;
    }

    setLoading(true);

    try {
      const response = await fetch("/api/shorten", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          originalUrl: parsedUrl.toString(),
          expiresAt: expiresAt ? new Date(expiresAt).toISOString() : null,
        }),
      });

      const data = await response.json();

      if (!response.ok) {
        throw new Error(
          data.message || data.error || `Request failed (${response.status})`
        );
      }

      if (!data.shortCode) {
        throw new Error("Backend response did not include shortCode.");
      }

      const shortUrl =
        data.shortUrl || `${window.location.origin}/${data.shortCode}`;

      const created: ShortenResponse = {
        shortCode: data.shortCode,
        shortUrl,
        expiresAt: data.expiresAt ?? null,
      };
      console.log("created", created);
      setResult(created);

      const newLink: ShortLink = {
        originalUrl,
        createdAt: new Date().toISOString(),
        clickCount: 0,
        shortCode: data.shortCode,
        shortUrl: data.shortUrl ?? `http://localhost:8080/${data.shortCode}`,
        expiresAt: data.expiresAt ?? null,
      };

      addLink(newLink);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Unable to shorten this URL.");
    } finally {
      setLoading(false);
    }
  }

  async function copyLink() {
    if (!result) return;

    try {
      await navigator.clipboard.writeText(result.shortCode || "");

      setCopied(true);

      window.setTimeout(() => {
        setCopied(false);
      }, 1800);
    } catch {
      setError("Clipboard access failed. Please copy manually.");
    }
  }

  return (
    <>
      <section className="hero">
        <div className="eyebrow">
          <Sparkles size={13} /> Link management, made simple
        </div>

        <h1>
          Short links.{" "}
          <span style={{ color: "var(--primary)" }}>Big possibilities.</span>
        </h1>

        <p>
          Turn long URLs into clean, shareable links. Manage your links from one
          simple dashboard.
        </p>
      </section>

      <section className="card">
        <form onSubmit={handleSubmit}>
          <label className="form-label" htmlFor="originalUrl">
            Paste your long URL
          </label>

          <div className="field-row">
            <div className="field-grow">
              <input
                id="originalUrl"
                className="field"
                type="url"
                placeholder="https://example.com/my-long-link"
                value={originalUrl}
                onChange={(e) => setOriginalUrl(e.target.value)}
                required
              />
            </div>

            <button className="primary-btn" type="submit" disabled={loading}>
              <Link2 size={17} />
              {loading ? "Creating..." : "Shorten URL"}
            </button>
          </div>

          <div style={{ marginTop: 20, maxWidth: 330 }}>
            <label className="form-label" htmlFor="expiresAt">
              Expiry date <span className="muted">(optional)</span>
            </label>

            <input
              id="expiresAt"
              className="field"
              type="datetime-local"
              value={expiresAt}
              onChange={(e) => setExpiresAt(e.target.value)}
            />

            <div className="hint">
              Leave empty if the link should not expire.
            </div>
          </div>

          {error && (
            <p className="error" role="alert">
              {error}
            </p>
          )}
        </form>

        {result && (
          <div className="result">
            <div className="result-title">
              <Check size={15} /> Your short link is ready
            </div>

            <a
              className="result-link"
              href={result.shortCode}
              target="_blank"
              rel="noreferrer"
            >
              {result.shortCode}
            </a>

            <div className="result-actions">
              <button
                className="secondary-btn"
                type="button"
                onClick={copyLink}
              >
                {copied ? <Check size={15} /> : <Copy size={15} />}
                {copied ? "Copied" : "Copy link"}
              </button>

              <a className="secondary-btn" href="/dashboard">
                View dashboard
              </a>
            </div>
          </div>
        )}
      </section>

      <div className="two-col" style={{ marginTop: 18 }}>
        <div className="card">
          <div className="eyebrow">01 · Create</div>
          <h3>Shorten in seconds</h3>
          <p className="muted">
            Paste a URL, optionally set an expiry, and create a compact link.
          </p>
        </div>

        <div className="card">
          <div className="eyebrow">02 · Track</div>
          <h3>See your link activity</h3>
          <p className="muted">
            Review saved links and refresh click analytics from your dashboard.
          </p>
        </div>
      </div>
    </>
  );
}

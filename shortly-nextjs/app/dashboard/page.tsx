"use client";

import { useMemo, useState } from "react";

import {
  BarChart3,
  Copy,
  Download,
  ExternalLink,
  RefreshCw,
  Search,
  Trash2
} from "lucide-react";

import { useLinks } from "@/app/providers/LinksProvider";

export default function DashboardPage() {
  const {
    links,
    hydrated,
    removeLink,
    updateClicks
  } = useLinks();

  const [query, setQuery] = useState("");
  const [sort, setSort] = useState("newest");
  const [refreshing, setRefreshing] = useState(false);
  const [notice, setNotice] = useState("");

  const filtered = useMemo(() => {
    const q = query.toLowerCase().trim();

    const result = links.filter(
      link =>
        !q ||
        link.shortCode.toLowerCase().includes(q) ||
        link.originalUrl.toLowerCase().includes(q)
    );

    return result.sort((a, b) =>
      sort === "clicks"
        ? (b.clickCount ?? 0) - (a.clickCount ?? 0)
        : new Date(b.createdAt).getTime() -
          new Date(a.createdAt).getTime()
    );
  }, [links, query, sort]);

  const totalClicks = links.reduce(
    (sum, link) => sum + (link.clickCount ?? 0),
    0
  );

  async function refreshAnalytics() {
    setRefreshing(true);
    setNotice("");

    const results = await Promise.allSettled(
      links.map(async link => {
        const response = await fetch(
          `/api/analytics/${encodeURIComponent(link.shortCode)}`,
          { cache: "no-store" }
        );

        if (!response.ok) {
          throw new Error("Analytics unavailable");
        }

        const data = await response.json();

        const count =
          typeof data === "number"
            ? data
            : Number(
                data.clickCount ??
                data.totalClicks ??
                data.clicks ??
                0
              );

        updateClicks(
          link.shortCode,
          Number.isFinite(count) ? count : 0
        );
      })
    );

    const failed = results.filter(
      item => item.status === "rejected"
    ).length;

    setNotice(
      failed
        ? `Could not refresh analytics for ${failed} link(s).`
        : "Analytics refreshed."
    );

    setRefreshing(false);
  }

  async function copy(text: string) {
    try {
      await navigator.clipboard.writeText(text);
      setNotice("Short link copied.");
    } catch {
      setNotice("Copy failed. Please copy manually.");
    }
  }

  function exportCsv() {
    const rows = [
      [
        "Short code",
        "Short URL",
        "Original URL",
        "Created at",
        "Expires at",
        "Clicks"
      ],
      ...links.map(link => [
        link.shortCode,
        link.shortUrl,
        link.originalUrl,
        link.createdAt,
        link.expiresAt ?? "",
        String(link.clickCount ?? 0)
      ])
    ];

    const csv = rows
      .map(row =>
        row
          .map(value =>
            `"${value.replaceAll('"', '""')}"`
          )
          .join(",")
      )
      .join("\n");

    const url = URL.createObjectURL(
      new Blob([csv], {
        type: "text/csv;charset=utf-8;"
      })
    );

    const anchor = document.createElement("a");
    anchor.href = url;
    anchor.download = "shortly-links.csv";
    anchor.click();

    URL.revokeObjectURL(url);
  }

  if (!hydrated) {
    return (
      <div className="card empty">
        Loading your saved links...
      </div>
    );
  }

  return (
    <>
      <div style={{ marginBottom: 28 }}>
        <div className="eyebrow">Overview</div>
        <h1 className="page-title">Your dashboard</h1>
        <p className="page-subtitle">
          Manage your saved links and check their click activity.
        </p>
      </div>

      <div className="stats">
        <div className="card stat">
          <div className="stat-label">SAVED LINKS</div>
          <div className="stat-value">{links.length}</div>
        </div>

        <div className="card stat">
          <div className="stat-label">TOTAL CLICKS</div>
          <div className="stat-value">{totalClicks}</div>
        </div>

        <div className="card stat">
          <div className="stat-label">ACTIVE IN THIS LIST</div>
          <div className="stat-value">{links.length}</div>
        </div>
      </div>

      <div className="section-heading">
        <div>
          <h2>Recent links</h2>
          <p className="hint">
            Links saved in this browser.
          </p>
        </div>

        <div className="toolbar">
          <div style={{ position: "relative" }}>
            <Search
              size={15}
              style={{
                position: "absolute",
                left: 12,
                top: 13,
                color: "var(--muted)"
              }}
            />

            <input
              className="field"
              style={{ paddingLeft: 36 }}
              placeholder="Search links..."
              value={query}
              onChange={e => setQuery(e.target.value)}
            />
          </div>

          <select
            className="field"
            style={{ minWidth: 145 }}
            value={sort}
            onChange={e => setSort(e.target.value)}
          >
            <option value="newest">Newest first</option>
            <option value="clicks">Most clicks</option>
          </select>

          <button
            className="secondary-btn"
            onClick={refreshAnalytics}
            disabled={refreshing || links.length === 0}
          >
            <RefreshCw size={14} />
            {refreshing ? "Refreshing" : "Refresh"}
          </button>

          <button
            className="secondary-btn"
            onClick={exportCsv}
            disabled={links.length === 0}
          >
            <Download size={14} />
            Export CSV
          </button>
        </div>
      </div>

      {notice && (
        <p className="hint" role="status">
          {notice}
        </p>
      )}

      <section className="card" style={{ padding: 10 }}>
        {filtered.length === 0 ? (
          <div className="empty">
            <BarChart3 size={28} />

            <strong>
              {links.length
                ? "No matching links"
                : "No links saved yet"}
            </strong>

            {links.length
              ? "Try a different search term."
              : "Create your first short link."}

            <div style={{ marginTop: 18 }}>
              <a href="/" className="primary-btn">
                Shorten a URL
              </a>
            </div>
          </div>
        ) : (
          <div className="table-wrap">
            <table className="links-table">
              <thead>
                <tr>
                  <th>Short link</th>
                  <th>Destination</th>
                  <th>Clicks</th>
                  <th>Created</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>

              <tbody>
                {filtered.map(link => {
                  const expired = link.expiresAt
                    ? new Date(link.expiresAt).getTime() <
                      Date.now()
                    : false;

                  return (
                    <tr key={link.shortCode}>
                      <td>
                        <a
                          className="short-link"
                          href={link.shortUrl}
                          target="_blank"
                          rel="noreferrer"
                        >
                          {link.shortUrl}
                        </a>
                      </td>

                      <td>
                        <div
                          className="original-link"
                          title={link.originalUrl}
                        >
                          {link.originalUrl}
                        </div>
                      </td>

                      <td>
                        <strong>{link.clickCount ?? 0}</strong>
                      </td>

                      <td>
                        {new Date(
                          link.createdAt
                        ).toLocaleDateString()}
                      </td>

                      <td>
                        <span
                          className="pill"
                          style={
                            expired
                              ? {
                                  background: "#fff0f0",
                                  color: "#c44545"
                                }
                              : {}
                          }
                        >
                          {expired ? "Expired" : "Saved"}
                        </span>
                      </td>

                      <td>
                        <div className="actions">
                          <button
                            className="icon-btn"
                            title="Copy short link"
                            onClick={() => copy(link.shortUrl)}
                          >
                            <Copy size={14} />
                          </button>

                          <a
                            className="icon-btn"
                            title="Open destination"
                            href={link.originalUrl}
                            target="_blank"
                            rel="noreferrer"
                          >
                            <ExternalLink size={14} />
                          </a>

                          <button
                            className="icon-btn"
                            title="Remove from this browser"
                            onClick={() =>
                              removeLink(link.shortCode)
                            }
                          >
                            <Trash2 size={14} />
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <p className="hint" style={{ marginTop: 14 }}>
        Removing a row only removes it from this browser's saved
        list. It does not delete or deactivate the URL in the
        backend.
      </p>
    </>
  );
}
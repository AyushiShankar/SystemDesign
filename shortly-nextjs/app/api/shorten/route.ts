import { NextRequest, NextResponse } from "next/server";

const BACKEND = process.env.BACKEND_URL || "http://127.0.0.1:8080";

const SHORT_LINK_BASE_URL =
  process.env.SHORT_LINK_BASE_URL || "http://localhost:8080";

export async function POST(request: NextRequest) {
  try {
    const body = await request.json();

    if (typeof body.originalUrl !== "string" || !body.originalUrl.trim()) {
      return NextResponse.json(
        { message: "originalUrl is required." },
        { status: 400 }
      );
    }

    const backendResponse = await fetch(`${BACKEND}/shortUrl`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        originalUrl: body.originalUrl,
        expiresAt: body.expiresAt ?? null,
      }),
      cache: "no-store",
    });

    const raw = await backendResponse.text();

    let data: Record<string, unknown>;

    try {
      data = raw ? JSON.parse(raw) : {};
    } catch {
      data = {
        message: raw || "Invalid backend response.",
      };
    }

    if (!backendResponse.ok) {
      return NextResponse.json(data, {
        status: backendResponse.status,
      });
    }

    const shortCode = typeof data.shortCode === "string" ? data.shortCode : "";

    if (!shortCode) {
      return NextResponse.json(
        { message: "Backend did not return a shortCode." },
        { status: 502 }
      );
    }

    const shortUrl =
      typeof data.shortUrl === "string" && data.shortUrl.trim()
        ? data.shortUrl
        : `${SHORT_LINK_BASE_URL.replace(/\/+$/, "")}/${encodeURIComponent(
            shortCode
          )}`;

    return NextResponse.json({
      ...data,
      shortCode,
      shortUrl,
    });
  } catch (error) {
    const message =
      error instanceof Error ? error.message : "Unable to reach backend.";

    return NextResponse.json({ message }, { status: 502 });
  }
}

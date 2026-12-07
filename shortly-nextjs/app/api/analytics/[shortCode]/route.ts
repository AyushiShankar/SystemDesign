import { NextRequest, NextResponse } from "next/server";

const BACKEND = process.env.BACKEND_URL || "http://127.0.0.1:8080";

export async function GET(
  _request: NextRequest,
  context: {
    params: Promise<{ shortCode: string }>;
  }
) {
  try {
    const { shortCode } = await context.params;

    const response = await fetch(
      `${BACKEND}/api/analytics/${encodeURIComponent(shortCode)}`,
      { cache: "no-store" }
    );

    const body = await response.text();

    let data: unknown;

    try {
      data = body ? JSON.parse(body) : {};
    } catch {
      data = { message: body };
    }

    return NextResponse.json(data, {
      status: response.status,
    });
  } catch (error) {
    const message =
      error instanceof Error ? error.message : "Unable to fetch analytics.";

    return NextResponse.json({ message }, { status: 502 });
  }
}

import { NextResponse } from 'next/server';

const BACKEND = process.env.BACKEND_URL || 'http://127.0.0.1:8080';
export const runtime = 'nodejs';

export async function POST(request: Request) {
  try {
    const body: unknown = await request.json();
    if (!body || typeof body !== 'object' || Array.isArray(body)) {
      return NextResponse.json({ message: 'Invalid JSON request' }, { status: 400 });
    }
    const dto = body as Record<string, unknown>;
    if (typeof dto.originalUrl !== 'string' || dto.originalUrl.length > 2048 ||
        (dto.expiresAt !== null && dto.expiresAt !== undefined && typeof dto.expiresAt !== 'string')) {
      return NextResponse.json({ message: 'Invalid originalUrl or expiresAt' }, { status: 400 });
    }

    const upstream = await fetch(`${BACKEND}/shortUrl`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ originalUrl: dto.originalUrl, expiresAt: dto.expiresAt ?? null }),
      cache: 'no-store',
      signal: AbortSignal.timeout(10000),
    });
    const result = await upstream.text();
    const contentType = upstream.headers.get('content-type') || '';
    // Preserve the backend status, including 400, 429 and 503.
    if (contentType.includes('application/json') || contentType.includes('application/problem+json')) {
      try { return NextResponse.json(JSON.parse(result), { status: upstream.status }); } catch { /* fall through */ }
    }
    return NextResponse.json(
      { message: upstream.ok ? 'Unexpected response from backend' : result.slice(0, 500) || 'Backend request failed' },
      { status: upstream.ok ? 502 : upstream.status },
    );
  } catch (error) {
    if (error instanceof SyntaxError) {
      return NextResponse.json({ message: 'Invalid JSON' }, { status: 400 });
    }
    return NextResponse.json({ message: 'Spring Boot is unavailable. Check port 8080.' }, { status: 502 });
  }
}

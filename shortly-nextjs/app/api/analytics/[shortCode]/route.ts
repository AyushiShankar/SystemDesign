import { NextResponse } from 'next/server';

const BACKEND = process.env.BACKEND_URL || 'http://127.0.0.1:8080';
export const runtime = 'nodejs';

export async function GET(
  _request: Request,
  { params }: { params: Promise<{ shortCode: string }> },
) {
  const { shortCode } = await params;
  if (!/^[A-Za-z0-9]{1,64}$/.test(shortCode)) {
    return NextResponse.json({ message: 'Invalid short code' }, { status: 400 });
  }
  try {
    const upstream = await fetch(`${BACKEND}/api/analytics/${encodeURIComponent(shortCode)}`, {
      cache: 'no-store',
      signal: AbortSignal.timeout(10000),
    });
    const result = await upstream.text();
    try {
      return NextResponse.json(JSON.parse(result), { status: upstream.status });
    } catch {
      return NextResponse.json({ message: result.slice(0, 500) || 'Analytics unavailable' }, {
        status: upstream.ok ? 502 : upstream.status,
      });
    }
  } catch {
    return NextResponse.json({ message: 'Spring Boot is unavailable. Check port 8080.' }, { status: 502 });
  }
}

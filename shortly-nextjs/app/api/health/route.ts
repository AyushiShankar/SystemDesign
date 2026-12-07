import { NextResponse } from 'next/server';

const BACKEND = process.env.BACKEND_URL || 'http://127.0.0.1:8080';
export const runtime = 'nodejs';

export async function GET() {
  try {
    const response = await fetch(`${BACKEND}/actuator/health`, {
      cache: 'no-store',
      signal: AbortSignal.timeout(3000),
    });
    if (!response.ok) return NextResponse.json({ status: 'DOWN' });
    const data: unknown = await response.json();
    const healthy = typeof data === 'object' && data !== null && 'status' in data && data.status === 'UP';
    return NextResponse.json({ status: healthy ? 'UP' : 'DOWN' });
  } catch {
    return NextResponse.json({ status: 'DOWN' });
  }
}

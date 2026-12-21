export async function GET(
  request: Request,
  { params }: { params: Promise<{ shortCode: string }> }
) {
  const { shortCode } = await params;
  const backend = process.env.BACKEND_URL;

  if (!backend) return new Response("Backend not configured", { status: 500 });

  try {
    const response = await fetch(
      `${backend}/${encodeURIComponent(shortCode)}`,
      {
        redirect: "manual",
        cache: "no-store",
      }
    );

    const location = response.headers.get("location");

    if (response.status === 302 && location) {
      return new Response(null, {
        status: 302,
        headers: {
          Location: location,
          "Cache-Control": "no-store",
        },
      });
    }

    return new Response("Link Unavailable", {
      status: response.ok ? 502 : response.status,
    });
  } catch {
    return new Response("Service unavailable", { status: 503 });
  }
}

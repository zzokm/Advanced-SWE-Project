import { allowedRoute } from "../../../../lib/routes";
type Context = { params: Promise<{ path: string[] }> };
async function forward(request: Request, { params }: Context) {
  const { path } = await params;
  if (!allowedRoute(request.method, path))
    return Response.json({ message: "Route unavailable." }, { status: 404 });
  const target = new URL(
    "/api/v1/" + path.join("/"),
    process.env.PAYLINK_API_ORIGIN ?? "http://localhost:8080",
  );
  target.search = new URL(request.url).search;
  const headers = new Headers({ Accept: "application/json" });
  for (const name of ["content-type", "idempotency-key"]) {
    const value = request.headers.get(name);
    if (value) headers.set(name, value);
  }
  try {
    const response = await fetch(target, {
      method: request.method,
      headers,
      body: request.method === "POST" ? await request.text() : undefined,
      cache: "no-store",
      redirect: "error",
      signal: AbortSignal.timeout(15000),
    });
    return new Response(response.body, {
      status: response.status,
      headers: {
        "content-type":
          response.headers.get("content-type") ?? "application/json",
        "cache-control": "no-store",
      },
    });
  } catch {
    return Response.json(
      { message: "The service did not respond. Try again." },
      { status: 503 },
    );
  }
}
export const GET = forward;
export const POST = forward;

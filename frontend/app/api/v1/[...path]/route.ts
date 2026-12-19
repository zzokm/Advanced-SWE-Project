import { timingSafeEqual } from "node:crypto";
import { cookies } from "next/headers";
import { NextResponse } from "next/server";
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
  if (path[0] === "support") {
    const expected = process.env.PAYLINK_SUPPORT_TOKEN;
    const supplied = request.headers.get("x-support-token") ?? "";
    const actor = request.headers.get("x-actor-id") ?? "";
    const a = Buffer.from(supplied), b = Buffer.from(expected ?? "");
    if (!expected || a.length !== b.length || !timingSafeEqual(a, b) || !actor.trim() || actor.length > 100)
      return Response.json({ message: "Support access is required." }, { status: 403 });
    if (request.method === "POST" && request.headers.get("sec-fetch-site") === "cross-site")
      return Response.json({ message: "Cross-site request rejected." }, { status: 403 });
    headers.set("X-Actor-Id", actor);
    headers.set("X-Actor-Role", "SUPPORT");
  }
  if (path[0] === "workspace") {
    if (request.method === "POST" && request.headers.get("sec-fetch-site") === "cross-site")
      return Response.json({ message: "Cross-site request rejected." }, { status: 403 });
    const jar = await cookies();
    const name = request.headers.get("x-paylink-preview") === "true"
      ? "paylink_preview_session" : "paylink_session";
    const token = jar.get(name)?.value;
    if (!token) return Response.json({ message: "Please open a new wallet session." }, { status: 401 });
    headers.set("Authorization", "Bearer " + token);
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
    const outgoing = new NextResponse(response.body, {
      status: response.status,
      headers: {
        "content-type": response.headers.get("content-type") ?? "application/json",
        "cache-control": "no-store",
      },
    });
    const token = response.headers.get("x-paylink-session");
    if (response.ok && token &&
        ((request.method === "POST" && path[0] === "customers" && (path.length === 1 || (path.length === 2 && path[1] === "sign-in"))) ||
         (request.method === "GET" && path.join("/") === "preview/account"))) {
      outgoing.cookies.set(path[0] === "preview" ? "paylink_preview_session" : "paylink_session", token, {
        httpOnly: true, sameSite: "strict", path: "/", maxAge: 30 * 24 * 60 * 60,
        secure: new URL(request.url).protocol === "https:" || request.headers.get("x-forwarded-proto") === "https",
      });
    }
    return outgoing;
  } catch {
    return Response.json({ message: "The service did not respond. Try again." }, { status: 503 });
  }
}
export const GET = forward;
export const POST = forward;

import { timingSafeEqual } from "node:crypto";
import { NextResponse, type NextRequest } from "next/server";

export function proxy(request: NextRequest) {
  const password = process.env.PAYLINK_DEMO_PASSWORD;
  if (!password) return NextResponse.next();

  const expected = Buffer.from("Basic " + Buffer.from("paylink:" + password).toString("base64"));
  const actual = Buffer.from(request.headers.get("authorization") ?? "");
  if (expected.length === actual.length && timingSafeEqual(expected, actual)) {
    return NextResponse.next();
  }
  return new NextResponse("PayLink demo access requires credentials.", {
    status: 401,
    headers: {
      "WWW-Authenticate": 'Basic realm="PayLink demo", charset="UTF-8"',
      "Cache-Control": "no-store",
    },
  });
}

const id = /^[a-f\d]{8}-[a-f\d]{4}-[a-f\d]{4}-[a-f\d]{4}-[a-f\d]{12}$/i;
export function allowedRoute(method: string, path: string[]) {
  const [group, key, operation] = path;
  if (method === "GET" && group === "support" && key === "refunds" && operation === "payments") return path.length === 4 && id.test(path[3]);
  if (group === "support" && ["refunds", "verifications"].includes(key))
    return (method === "GET" && path.length === 2) ||
      (method === "POST" && path.length === 4 && id.test(operation) && ["approve", "reject"].includes(path[3]));
  if (method === "GET") {
    if (group === "workspace")
      return (key === "refunds" && (path.length === 2 || (path.length === 3 && id.test(operation)))) ||
        (path.length === 2 && ["inbox", "preview-refunds"].includes(key)) ||
        (path.length === 3 && ["payments", "top-ups"].includes(key) && id.test(operation));
    if (group === "billers") return path.length === 1;
    if (group === "preview") return path.length === 2 && key === "account";
    if (group === "payments" || group === "customers")
      return (
        (path.length === 2 && id.test(key)) ||
        (group === "customers" &&
          path.length === 4 &&
          id.test(key) &&
          operation === "verification-requests" &&
          path[3] === "latest")
      );
    return (
      group === "wallets" &&
      path.length === 3 &&
      id.test(key) &&
      ["balance", "transactions"].includes(operation)
    );
  }
  if (method !== "POST") return false;
  if (group === "workspace")
    return (path.length === 4 && key === "preview-refunds" && id.test(operation) && ["approve", "reject"].includes(path[3])) ||
      (path.length === 3 && key === "refunds" && id.test(operation)) ||
      (path.length === 3 && key === "inbox" && operation === "read-all") ||
      path.length === 4 && key === "inbox" && id.test(operation) && path[3] === "read";
  if (group === "preview") return path.length === 2 && key === "reset";
  if (group === "customers")
    return (
      path.length === 1 ||
      (path.length === 2 && key === "sign-in") ||
      (path.length === 3 &&
        id.test(key) &&
        operation === "verification-requests")
    );
  if (group === "payments")
    return path.length === 1 || (path.length === 2 && key === "inquiry");
  return (
    group === "wallets" &&
    path.length === 3 &&
    id.test(key) &&
    operation === "top-ups"
  );
}

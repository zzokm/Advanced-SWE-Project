import { cookies } from "next/headers";
import { WalletApp } from "../components/wallet";

export default async function Page() {
  const preferences = await cookies();
  return <WalletApp initialCollapsed={preferences.get("paylink-collapsed")?.value === "true"} />;
}

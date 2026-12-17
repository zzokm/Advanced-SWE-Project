import type { Metadata } from "next";
import localFont from "next/font/local";
import { ThemeProvider } from "next-themes";
import { Toaster } from "../components/sonner";
import "./globals.css";

const jakarta = localFont({
  src: "../PlusJakartaSans.ttf",
  weight: "200 800",
  display: "swap",
});
export const metadata: Metadata = {
  title: "PayLink Wallet",
  description: "Manage your wallet and pay bills.",
};
export default function Layout({
  children,
}: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="en" suppressHydrationWarning>
      <body className={jakarta.className}>
        <ThemeProvider
          attribute="data-theme"
          defaultTheme="dark"
          enableSystem={false}
          disableTransitionOnChange
        >
          {children}
          <Toaster />
        </ThemeProvider>
      </body>
    </html>
  );
}

import type { Metadata } from "next";
import { connection } from "next/server";
import "./globals.css";

export const instant = false;

export const metadata: Metadata = {
  title: "InnoDareDevil DB Bridge",
  description: "Connect. Transform. Migrate. Validate.",
};

export default async function RootLayout({ children }: LayoutProps<"/">) {
  await connection();
  return (
    <html lang="en" className="h-full antialiased">
      <body className="min-h-full flex flex-col">{children}</body>
    </html>
  );
}

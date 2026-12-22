import type { Metadata } from "next";
import { connection } from "next/server";
import { CredentialsProvider } from "@/components/credentials-context";
import { Toaster } from "@/components/ui/sonner";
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
      <body className="min-h-full flex flex-col">
        <CredentialsProvider>
          {children}
          <Toaster />
        </CredentialsProvider>
      </body>
    </html>
  );
}

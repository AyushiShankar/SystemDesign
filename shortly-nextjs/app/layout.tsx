import type { Metadata } from "next";
import "./globals.css";

import { LinksProvider } from "@/app/providers/LinksProvider";
import { SiteHeader } from "@/app/components/SiteHeader";

export const metadata: Metadata = {
  title: "Shortly — URL Shortener",
  description: "Create, manage and track short links.",
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="en">
      <body>
        <LinksProvider>
          <SiteHeader />

          <main className="main-shell">{children}</main>

          <footer className="footer">
            Shortly · Simple links, useful insights
          </footer>
        </LinksProvider>
      </body>
    </html>
  );
}

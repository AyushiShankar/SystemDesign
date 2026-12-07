"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";

export function SiteHeader() {
  const pathname = usePathname();

  return (
    <header className="topbar">
      <div className="topbar-inner">
        <Link href="/" className="brand">
          short<span>ly.</span>
        </Link>

        <nav className="nav">
          <Link
            className={pathname === "/" ? "active" : ""}
            href="/"
          >
            Shorten URL
          </Link>

          <Link
            className={
              pathname.startsWith("/dashboard") ? "active" : ""
            }
            href="/dashboard"
          >
            Dashboard
          </Link>
        </nav>
      </div>
    </header>
  );
}
import type { Metadata } from 'next';
import './globals.css';

export const metadata: Metadata = {
  title: 'Shortly — Short links, clear insights',
  description: 'Create short links and see click analytics with a Next.js + Spring Boot stack.',
};

export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="en">
      <body className="antialiased">{children}</body>
    </html>
  );
}

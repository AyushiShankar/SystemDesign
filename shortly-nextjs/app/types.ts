export type ShortLink = {
  shortCode: string;
  shortUrl: string;
  originalUrl: string;
  createdAt: string;
  expiresAt: string | null;
  clickCount?: number;
};

export type ShortenResponse = {
  shortCode: string;
  shortUrl?: string;
  expiresAt?: string | null;
};
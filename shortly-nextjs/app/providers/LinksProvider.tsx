"use client";

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
} from "react";

import type { ShortLink } from "@/app/types";

const STORAGE_KEY = "shortly-recent-links";

type LinksContextValue = {
  links: ShortLink[];
  hydrated: boolean;
  addLink: (link: ShortLink) => void;
  removeLink: (shortCode: string) => void;
  updateClicks: (shortCode: string, count: number) => void;
};

const LinksContext = createContext<LinksContextValue | null>(null);

export function LinksProvider({ children }: { children: React.ReactNode }) {
  const [links, setLinks] = useState<ShortLink[]>([]);
  const [hydrated, setHydrated] = useState(false);

  /* eslint-disable react-hooks/set-state-in-effect -- Restore saved links after browser hydration. */

  useEffect(() => {
    try {
      const stored = localStorage.getItem(STORAGE_KEY);

      if (stored) {
        const parsed = JSON.parse(stored);

        if (Array.isArray(parsed)) {
          const baseUrl = process.env.NEXT_PUBLIC_SHORT_LINK_BASE_URL?.replace(
            /\/+$/,
            ""
          );

          setLinks(
            (parsed as ShortLink[]).map((link) => ({
              ...link,
              shortUrl: baseUrl
                ? `${baseUrl}/${encodeURIComponent(link.shortCode)}`
                : link.shortUrl,
            }))
          );
        }
      }
    } catch {
      localStorage.removeItem(STORAGE_KEY);
    } finally {
      setHydrated(true);
    }
  }, []);

  /* eslint-enable react-hooks/set-state-in-effect */

  useEffect(() => {
    if (hydrated) {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(links));
    }
  }, [links, hydrated]);

  const addLink = useCallback((link: ShortLink) => {
    setLinks((current) => [
      link,
      ...current.filter((item) => item.shortCode !== link.shortCode),
    ]);
  }, []);

  const removeLink = useCallback((shortCode: string) => {
    setLinks((current) =>
      current.filter((item) => item.shortCode !== shortCode)
    );
  }, []);

  const updateClicks = useCallback((shortCode: string, count: number) => {
    setLinks((current) =>
      current.map((item) =>
        item.shortCode === shortCode ? { ...item, clickCount: count } : item
      )
    );
  }, []);

  const value = useMemo(
    () => ({
      links,
      hydrated,
      addLink,
      removeLink,
      updateClicks,
    }),
    [links, hydrated, addLink, removeLink, updateClicks]
  );

  return (
    <LinksContext.Provider value={value}>{children}</LinksContext.Provider>
  );
}

export function useLinks() {
  const context = useContext(LinksContext);

  if (!context) {
    throw new Error("useLinks must be used inside LinksProvider");
  }

  return context;
}

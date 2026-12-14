"use client";

import { useSyncExternalStore } from "react";
import { siteConfig } from "@/config/site";
import { clockIn } from "@/lib/opening-hours";

function subscribe(callback: () => void) {
  const id = setInterval(callback, 1000);
  return () => clearInterval(id);
}

const getSnapshot = () => Date.now();
const getServerSnapshot = () => undefined;

// The current time in Gabon, ticking every second. Nothing renders until the browser ticks, so it never disagrees with the server's render.
export function GabonClock() {
  const now = useSyncExternalStore(subscribe, getSnapshot, getServerSnapshot);
  if (!now) return null;
  return <span className="tabular-nums">{clockIn(new Date(now), siteConfig.timezone).label}</span>;
}

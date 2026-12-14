import { siteConfig } from "@/config/site";

const WEEKDAYS: Record<string, number> = { Sun: 0, Mon: 1, Tue: 2, Wed: 3, Thu: 4, Fri: 5, Sat: 6 };

// The day of week (0 = Sunday) and minutes since midnight, read in the given IANA timezone, with "HH:mm:ss" for display.
export function clockIn(date: Date, timezone: string): { day: number; minutes: number; label: string } {
  const parts = new Intl.DateTimeFormat("en-US", { timeZone: timezone, weekday: "short", hour: "2-digit", minute: "2-digit", second: "2-digit", hourCycle: "h23" }).formatToParts(date);
  const get = (type: string) => parts.find((part) => part.type === type)?.value ?? "";
  return { day: WEEKDAYS[get("weekday")] ?? 0, minutes: Number(get("hour")) * 60 + Number(get("minute")), label: `${get("hour")}:${get("minute")}:${get("second")}` };
}

// Whether the office is open at `now`, read in the company's own timezone.
export function isOpenAt(now: Date): boolean {
  const { day, minutes } = clockIn(now, siteConfig.timezone);
  const today = siteConfig.hours.find((entry) => (entry.days as readonly number[]).includes(day));
  return Boolean(today?.hours && minutes >= today.hours.from && minutes < today.hours.to);
}

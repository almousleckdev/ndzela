import { format, isSameDay, subDays } from "date-fns";
import { fr } from "date-fns/locale";
import type { AuditLog } from "@/features/audit/types";

export type AuditEntry =
  | { kind: "single"; log: AuditLog }
  | { kind: "views"; actor: string; country: AuditLog["country"]; logs: AuditLog[] };

export interface DayGroup {
  key: string;
  label: string;
  entries: AuditEntry[];
}

function dayLabel(date: Date, today: Date): string {
  if (isSameDay(date, today)) return "Aujourd'hui";
  if (isSameDay(date, subDays(today, 1))) return "Hier";
  return format(date, "EEEE d MMMM yyyy", { locale: fr });
}

function sameRun(a: AuditLog, b: AuditLog): boolean {
  return a.action === "PAGE_VIEWED" && b.action === "PAGE_VIEWED" && a.actor === b.actor && (a.country?.code ?? null) === (b.country?.code ?? null);
}

function collapseDay(logs: AuditLog[]): AuditEntry[] {
  const entries: AuditEntry[] = [];
  let run: AuditLog[] = [];
  const flush = () => {
    if (run.length === 0) return;
    entries.push(run.length === 1 ? { kind: "single", log: run[0] } : { kind: "views", actor: run[0].actor, country: run[0].country, logs: run });
    run = [];
  };
  for (const log of logs) {
    if (run.length > 0 && sameRun(run[run.length - 1], log)) run.push(log);
    else { flush(); run = [log]; }
  }
  flush();
  return entries;
}

// Groups by local calendar day, newest first (the backend already orders rows that way); within a
// day, a run of consecutive same-actor/same-country page views collapses into one summary entry.
export function groupAuditLog(logs: AuditLog[], today: Date = new Date()): DayGroup[] {
  const buckets: { key: string; date: Date; logs: AuditLog[] }[] = [];
  for (const log of logs) {
    const date = new Date(log.createdAt);
    const key = format(date, "yyyy-MM-dd");
    const last = buckets[buckets.length - 1];
    if (last && last.key === key) last.logs.push(log);
    else buckets.push({ key, date, logs: [log] });
  }
  return buckets.map((b) => ({ key: b.key, label: dayLabel(b.date, today), entries: collapseDay(b.logs) }));
}

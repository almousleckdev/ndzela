import { formatFcfa } from "@/lib/money";
import { cn } from "@/lib/utils";

export type Tone = "good" | "watch" | "alert" | "bad" | "critical" | "neutral" | "info";

const DOT: Record<Tone, string> = { good: "bg-emerald-600", watch: "bg-amber-500", alert: "bg-orange-600", bad: "bg-red-600", critical: "bg-red-900", neutral: "bg-slate-400", info: "bg-sky-600" };

// A status as a coloured dot and a word
export function Status({ tone, children }: { tone: Tone; children: React.ReactNode }) {
  return <span className="inline-flex items-center gap-2 whitespace-nowrap"><span aria-hidden className={cn("h-2 w-2 rounded-full", DOT[tone])} />{children}</span>;
}

// Two lines
export function Stack({ primary, secondary, primaryClassName }: { primary: React.ReactNode; secondary?: React.ReactNode; primaryClassName?: string }) {
  return (
    <div className="min-w-0 max-w-[26rem]">
      <div className={cn("truncate font-medium text-ink", primaryClassName)}>{primary}</div>
      {secondary ? <div className="truncate text-xs text-muted">{secondary}</div> : null}
    </div>
  );
}

export function Money({ value, muted }: { value: number; muted?: boolean }) {
  return <span className={cn("tabular-nums", muted && "text-muted")}>{formatFcfa(value)}</span>;
}

export function None() {
  return <span className="text-muted">-</span>;
}

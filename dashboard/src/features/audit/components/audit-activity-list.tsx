"use client";

import { useState } from "react";
import { AuditDetailDialog } from "@/features/audit/components/audit-detail-dialog";
import { AuditRow } from "@/features/audit/components/audit-row";
import type { DayGroup } from "@/features/audit/lib/audit-grouping";
import { formatTime } from "@/lib/time";
import type { AuditLog } from "@/features/audit/types";

// The audit log as a day-grouped feed: ordinary rows for single entries, an expandable
// summary line for a collapsed run of consecutive same-actor/same-country page views.
export function AuditActivityList({ groups, isGlobal }: { groups: DayGroup[]; isGlobal: boolean }) {
  const [openGroups, setOpenGroups] = useState<Set<string>>(new Set());
  const [selected, setSelected] = useState<AuditLog | null>(null);

  const toggle = (key: string) => {
    setOpenGroups((prev) => {
      const next = new Set(prev);
      if (next.has(key)) next.delete(key);
      else next.add(key);
      return next;
    });
  };

  return (
    <div>
      {groups.map((group) => (
        <div key={group.key}>
          <div className="sticky top-0 border-b border-line bg-slate-50 px-4 py-1.5 text-xs font-semibold uppercase tracking-wide text-muted">{group.label}</div>
          {group.entries.map((entry, index) => {
            const key = `${group.key}-${index}`;
            if (entry.kind === "single") return <AuditRow key={key} log={entry.log} isGlobal={isGlobal} onClick={() => setSelected(entry.log)} />;
            const open = openGroups.has(key);
            const earliest = entry.logs[entry.logs.length - 1];
            const latest = entry.logs[0];
            return (
              <div key={key}>
                <button type="button" onClick={() => toggle(key)} className="flex w-full items-center gap-4 border-b border-line px-4 py-2.5 text-left text-sm hover:bg-slate-50">
                  <span className="w-48 shrink-0 truncate break-all">{entry.actor}</span>
                  <span className="text-muted">{entry.logs.length} pages consultées entre {formatTime(earliest.createdAt)} et {formatTime(latest.createdAt)}</span>
                </button>
                {open && (
                  <div className="divide-y divide-line border-b border-line bg-slate-50/60">
                    {entry.logs.map((log) => (
                      <button key={log.id} type="button" onClick={() => setSelected(log)} className="flex w-full items-center gap-4 px-4 py-1.5 pl-12 text-left text-sm hover:bg-slate-100">
                        <span className="w-14 shrink-0 tabular-nums text-muted">{formatTime(log.createdAt)}</span>
                        <span>{log.target}</span>
                      </button>
                    ))}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      ))}
      {selected && <AuditDetailDialog log={selected} onClose={() => setSelected(null)} />}
    </div>
  );
}

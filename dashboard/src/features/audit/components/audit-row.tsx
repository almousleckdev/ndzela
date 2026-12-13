"use client";

import { Stack, Status } from "@/components/data-table/cells";
import { CountryFlag } from "@/features/tenancy/components/country-flag";
import { actionLabel, targetTypeLabel } from "@/features/audit/lib/audit-labels";
import { formatTime } from "@/lib/time";
import type { AuditLog } from "@/features/audit/types";

// One audit log entry as a clickable row; clicking opens its detail dialog.
export function AuditRow({ log, isGlobal, onClick }: { log: AuditLog; isGlobal: boolean; onClick: () => void }) {
  return (
    <button type="button" onClick={onClick} className="flex w-full items-center gap-4 border-b border-line px-4 py-2.5 text-left text-sm hover:bg-slate-50">
      <span className="w-14 shrink-0 whitespace-nowrap tabular-nums text-muted">{formatTime(log.createdAt)}</span>
      <span className="w-48 shrink-0 truncate break-all">{log.actor}</span>
      <Stack primary={actionLabel(log.action)} secondary={log.details ?? log.reason}
        primaryClassName={log.action === "DRIVER_PAYMENT_FAILED" ? "text-red-600" : undefined} />
      <Stack primary={log.target} secondary={targetTypeLabel(log.targetType)} />
      {isGlobal && (
        <span className="w-28 shrink-0">
          {log.country ? <span className="inline-flex items-center gap-2"><CountryFlag code={log.country.code} />{log.country.name}</span> : <span className="text-muted">Global</span>}
        </span>
      )}
      <span className="ml-auto shrink-0"><Status tone={log.result === "SUCCESS" ? "good" : "bad"}>{log.result === "SUCCESS" ? "Réussi" : "Échec"}</Status></span>
    </button>
  );
}

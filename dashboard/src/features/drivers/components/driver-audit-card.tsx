"use client";

import { Card, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { Status } from "@/components/data-table/cells";
import { useAsync } from "@/hooks/use-async";
import { actionLabel } from "@/features/audit/lib/audit-labels";
import { auditService } from "@/features/audit/services/audit.service";

const dateTime = (iso: string) => new Date(iso).toLocaleString("fr-FR");

// Everything this one driver did in the mobile app: logins, lockouts, and payment attempts.
export function DriverAuditCard({ driverId }: { driverId: string }) {
  const log = useAsync(
    () => auditService.search({ action: "", actor: "", targetType: "", from: "", to: "", actorType: "DRIVER", targetId: driverId }, 0, 20, "createdAt,desc"),
    [driverId],
  );

  return (
    <Card>
      <CardTitle>Journal d&apos;audit</CardTitle>
      {log.isLoading && !log.data ? <Skeleton className="h-16 w-full" /> : !log.data || log.data.items.length === 0 ? (
        <p className="text-sm text-slate-500">Aucune activité enregistrée dans l&apos;application mobile.</p>
      ) : (
        <ul className="divide-y divide-slate-100 text-sm">
          {log.data.items.map((entry) => (
            <li key={entry.id} className="flex items-start justify-between gap-4 py-3">
              <div>
                <p className="font-medium text-slate-900">{actionLabel(entry.action)}</p>
                {(entry.reason ?? entry.details) && <p className="text-xs text-slate-500">{entry.reason ?? entry.details}</p>}
                <p className="text-xs text-slate-500">{dateTime(entry.createdAt)}</p>
              </div>
              <Status tone={entry.result === "SUCCESS" ? "good" : "bad"}>{entry.result === "SUCCESS" ? "Réussi" : "Échec"}</Status>
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}

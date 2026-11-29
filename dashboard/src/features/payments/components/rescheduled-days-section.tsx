"use client";

import { Badge } from "@/components/ui/badge";
import { useAsync } from "@/hooks/use-async";
import { formatDateTime } from "@/lib/time";
import { formatRentDayWithYear } from "@/features/payments/lib/payment-labels";
import { paymentsService } from "@/features/payments/services/payments.service";

// The rent days staff pushed to the end of the contract (ADR-0047): the contract's day count does not move, so they are listed here.
export function RescheduledDaysSection({ driverId, version = 0 }: { driverId: string; version?: number }) {
  const pushed = useAsync(() => paymentsService.rescheduledDays(driverId), [driverId, version]);

  if (pushed.error && !pushed.isLoading) {
    return <p role="alert" className="text-sm text-red-600">Impossible de charger les jours rééchelonnés. Actualisez la page.</p>;
  }
  const days = pushed.data ?? [];
  if (days.length === 0) return null;
  const last = days.map((d) => d.newDay).sort()[days.length - 1];

  return (
    <section className="rounded-lg border border-blue-200 bg-blue-50/50 p-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <h3 className="text-sm font-semibold text-slate-900">Jours rééchelonnés</h3>
          <Badge variant="info">{days.length} jour{days.length > 1 ? "s" : ""}</Badge>
        </div>
        <p className="text-xs font-medium text-slate-700">Dernier jour reporté : {formatRentDayWithYear(last)}</p>
      </div>
      <p className="mt-1 text-xs text-slate-600">Ces loyers sont reportés à la fin du contrat et seront dus aux nouvelles dates. Le nombre total de jours et la date de fin prévue du contrat ne changent pas.</p>
      <ul className="mt-3 max-h-72 divide-y divide-blue-100 overflow-y-auto rounded-md border border-blue-100 bg-white">
        {days.map((d) => (
          <li key={d.id} className="px-3 py-2 text-sm">
            <p className="font-medium text-slate-900">
              <span className="text-slate-500 line-through">{formatRentDayWithYear(d.originalDay)}</span>
              <span aria-label="reporté au" className="mx-2 text-slate-400">→</span>
              <span>{formatRentDayWithYear(d.newDay)}</span>
            </p>
            <p className="mt-0.5 break-words text-xs text-slate-500">
              <span className="text-slate-700">{d.reason}</span> · par {d.rescheduledBy}{d.rescheduledAt ? `, le ${formatDateTime(d.rescheduledAt)}` : ""}
            </p>
          </li>
        ))}
      </ul>
    </section>
  );
}

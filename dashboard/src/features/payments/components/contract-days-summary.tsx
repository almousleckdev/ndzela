"use client";

import { useAsync } from "@/hooks/use-async";
import { formatFcfa, formatFcfaOrDash } from "@/lib/money";
import { paymentsService } from "@/features/payments/services/payments.service";
import type { DayView } from "@/features/payments/types";

interface ContractDaysSummaryProps {
  driverId: string;
  days: DayView[];
  dailyRent: number | null;
  paidAmount: number;
  version?: number;
}

const PAID = new Set(["PAID_ON_TIME", "PAID_LATE"]);

// Totals since the contract started: full days paid at the daily rent, half days paid at half of it,
// rescheduled days, and declared stops — everything the "Recharges en station" section does not cover.
export function ContractDaysSummary({ driverId, days, dailyRent, paidAmount, version = 0 }: ContractDaysSummaryProps) {
  const rescheduled = useAsync(() => paymentsService.rescheduledDays(driverId), [driverId, version]);
  const incidents = useAsync(() => paymentsService.incidents(driverId), [driverId, version]);

  const paidDays = days.filter((d) => PAID.has(d.status));
  const halfRent = dailyRent == null ? null : Math.round(dailyRent / 2);
  const fullDays = dailyRent == null ? [] : paidDays.filter((d) => d.amount === dailyRent);
  const halfDays = halfRent == null ? [] : paidDays.filter((d) => d.amount === halfRent);
  const stops = (incidents.data ?? []).filter((i) => i.kind === "STOP" && !i.cancelledAt).length;

  const stats = [
    { label: "Total payé à ce jour", value: formatFcfa(paidAmount) },
    { label: `Jours pleins payés (${formatFcfaOrDash(dailyRent)})`, value: String(fullDays.length) },
    { label: `Demi-journées payées (${formatFcfaOrDash(halfRent)})`, value: String(halfDays.length) },
    { label: "Jours rééchelonnés", value: String(rescheduled.data?.length ?? 0) },
    { label: "Arrêts de loyer déclarés", value: String(stops) },
  ];

  return (
    <div className="rounded-lg border border-slate-100 bg-slate-50/60 p-4">
      <h3 className="mb-3 text-sm font-semibold text-slate-900">Récapitulatif des jours</h3>
      <dl className="grid grid-cols-2 gap-3 sm:grid-cols-5">
        {stats.map((s) => (
          <div key={s.label}><dt className="text-xs text-slate-500">{s.label}</dt><dd className="text-sm font-semibold text-slate-900">{s.value}</dd></div>
        ))}
      </dl>
    </div>
  );
}

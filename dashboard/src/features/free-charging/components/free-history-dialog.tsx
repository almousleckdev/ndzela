"use client";

import { Dialog } from "@/components/ui/dialog";
import { useAsync } from "@/hooks/use-async";
import { formatDateTime } from "@/lib/time";
import { reasonLabel } from "@/features/charging/lib/stop-reason";
import { freeChargingService } from "@/features/free-charging/services/free-charging.service";

const kwh = (value: number) => `${new Intl.NumberFormat("fr-FR", { maximumFractionDigits: 3 }).format(value)} kWh`;
const when = (iso: string | null) => (iso ? formatDateTime(iso) : "-");

// How many times one driver charged free, and every one of those charges
export function FreeHistoryDialog({ driverId, driverName, onClose }: { driverId: string; driverName: string; onClose: () => void }) {
  const history = useAsync(() => freeChargingService.history(driverId), [driverId]);
  const h = history.data;

  return (
    <Dialog isOpen onClose={onClose} title={`Recharges offertes de ${driverName}`} className="max-w-2xl">
      <div className="space-y-4 overflow-y-auto">
        {history.error ? <p role="alert" className="text-sm text-red-600">Impossible de charger l&apos;historique. Fermez puis réessayez.</p>
          : !h ? <p className="text-sm text-slate-600">Chargement…</p>
          : h.total === 0 ? <p className="text-sm text-slate-600">Ce chauffeur n&apos;a encore utilisé aucune recharge offerte.</p> : (
            <>
              <dl className="grid grid-cols-2 gap-3 rounded-lg border border-slate-100 bg-slate-50/60 p-4 sm:grid-cols-4">
                <div><dt className="text-xs text-slate-500">Recharges offertes</dt><dd data-testid="free-total" className="text-lg font-semibold text-slate-900">{h.total}</dd></div>
                <div><dt className="text-xs text-slate-500">Énergie offerte</dt><dd className="text-sm font-semibold text-slate-900">{kwh(h.totalEnergyKwh)}</dd></div>
                <div><dt className="text-xs text-slate-500">Première</dt><dd className="text-sm font-semibold text-slate-900">{when(h.firstUsedAt)}</dd></div>
                <div><dt className="text-xs text-slate-500">Dernière</dt><dd className="text-sm font-semibold text-slate-900">{when(h.lastUsedAt)}</dd></div>
              </dl>
              <ul className="max-h-72 divide-y divide-slate-100 overflow-y-auto rounded-lg border border-slate-200">
                {h.items.map((use) => (
                  <li key={use.sessionId} className="flex flex-wrap items-center justify-between gap-2 px-3 py-2 text-sm">
                    <span className="font-medium tabular-nums text-slate-900">{when(use.startedAt)}</span>
                    <span className="text-slate-500">{reasonLabel(use.stopReason, false) ?? ""}</span>
                    <span className="tabular-nums text-slate-900">{use.energyKwh === null ? "-" : kwh(use.energyKwh)}</span>
                  </li>
                ))}
              </ul>
              <p className="text-xs text-slate-500">Le total comprend les recharges accordées après une coupure.</p>
            </>
          )}
      </div>
    </Dialog>
  );
}

"use client";

import { useState } from "react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { useAsync } from "@/hooks/use-async";
import { useToast } from "@/hooks/use-toast";
import { getErrorMessage } from "@/lib/errors";
import { IncidentDialog } from "@/features/payments/components/incident-dialog";
import { paymentsService } from "@/features/payments/services/payments.service";
import type { IncidentCause, IncidentKind } from "@/features/payments/types";

const CAUSES: Record<IncidentCause, string> = { ELECTRICITY: "Coupure d'électricité", LATE_SIGNING: "Contrat signé après 12 h", OTHER: "Autre" };
const day = (iso: string) => new Date(`${iso}T00:00:00`).toLocaleDateString("fr-FR", { weekday: "short", day: "numeric", month: "short", year: "numeric" });

// A half day and a stop (arrêt) are different things, with different rent consequences; each gets its
// own tab, its own list and its own "Déclarer" action — never mixed into one undifferentiated history.
const COPY: Record<IncidentKind, { hint: string; button: string; empty: string }> = {
  HALF_DAY: { hint: "Le chauffeur ne paie que la moitié du loyer ce jour-là.", button: "Déclarer une demi-journée", empty: "Aucune demi-journée déclarée." },
  STOP: { hint: "Le chauffeur ne paie pas de loyer ce jour-là.", button: "Déclarer un arrêt", empty: "Aucun arrêt de loyer déclaré." },
};

// One kind (half day or stop) of the driver's declared rent incidents (tab of "Gérer les arrêts").
export function HalfDaysPanel({ driverId, driverName, contractStart, kind, canDeclare, onChanged }: { driverId: string; driverName: string; contractStart?: string; kind: IncidentKind; canDeclare: boolean; onChanged: () => void }) {
  const { addToast } = useToast();
  const list = useAsync(() => paymentsService.incidents(driverId), [driverId]);
  const [declaring, setDeclaring] = useState(false);
  const copy = COPY[kind];
  const items = (list.data ?? []).filter((item) => item.kind === kind);

  const cancel = async (id: string) => {
    try {
      await paymentsService.cancelIncident(driverId, id);
      addToast({ title: "Succès", description: "Déclaration annulée : le loyer complet est dû ce jour.", type: "success" });
      list.reload();
      onChanged();
    } catch (failure) {
      addToast({ title: "Erreur", description: getErrorMessage(failure, "Impossible d'annuler."), type: "error" });
    }
  };

  return (
    <div className="space-y-4">
      {canDeclare && (
        <div className="flex flex-wrap items-center justify-between gap-2">
          <p className="text-sm text-slate-600">{copy.hint}</p>
          <Button onClick={() => setDeclaring(true)}>{copy.button}</Button>
        </div>
      )}
      {!list.data ? <Skeleton className="h-16 w-full" /> : items.length === 0 ? (
        <p className="text-sm text-slate-500">{copy.empty}</p>
      ) : (
        <ul className="divide-y divide-slate-100 rounded-lg border border-slate-200">
          {items.map((item) => (
            <li key={item.id} className="flex flex-wrap items-center justify-between gap-2 px-3 py-2.5 text-sm">
              <div>
                <p className="font-medium text-slate-900">{day(item.day)}</p>
                <p className="text-xs text-slate-500">{CAUSES[item.cause]}{item.hours ? ` (${item.hours} h)` : ""}{item.note ? ` · ${item.note}` : ""} · par {item.createdBy}</p>
              </div>
              <div className="flex items-center gap-2">
                {item.cancelledAt ? <Badge variant="neutral">Annulée</Badge> : <Badge variant="info">Active</Badge>}
                {canDeclare && !item.cancelledAt && <Button variant="ghost" size="sm" className="text-red-600 hover:bg-red-50" onClick={() => cancel(item.id)}>Annuler</Button>}
              </div>
            </li>
          ))}
        </ul>
      )}
      {declaring && <IncidentDialog driverId={driverId} driverName={driverName} kind={kind} contractStart={contractStart} onClose={() => setDeclaring(false)} onSaved={() => { setDeclaring(false); list.reload(); onChanged(); }} />}
    </div>
  );
}

"use client";

import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { CountryFlag } from "@/features/tenancy/components/country-flag";
import { actionLabel, targetTypeLabel } from "@/features/audit/lib/audit-labels";
import { formatDateTimeExact } from "@/lib/time";
import type { AuditLog } from "@/features/audit/types";

function Rows({ rows }: { rows: [string, React.ReactNode][] }) {
  return (
    <dl className="divide-y divide-slate-100">
      {rows.map(([label, value]) => (
        <div key={label} className="flex justify-between gap-4 py-1.5 text-sm"><dt className="text-slate-500">{label}</dt><dd className="text-right font-medium text-slate-900">{value ?? "-"}</dd></div>
      ))}
    </dl>
  );
}

// The backend stores exactly what the provider said, including nothing at all when it gave no
// reason - this is the one place that decides what to show a French-speaking staff member instead.
const NO_REASON_GIVEN: Record<string, string> = {
  DRIVER_PAYMENT_FAILED: "L'opérateur a refusé ou annulé le paiement, sans donner de raison.",
};

// One audit log row, in full - including the fields the table truncates or omits.
export function AuditDetailDialog({ log, onClose }: { log: AuditLog; onClose: () => void }) {
  const detail = log.reason ?? log.details ?? NO_REASON_GIVEN[log.action];
  return (
    <Dialog isOpen onClose={onClose} title={actionLabel(log.action)} description={formatDateTimeExact(log.createdAt)} className="max-w-lg">
      <div className="space-y-5">
        <Rows rows={[
          ["Acteur", log.actor],
          ["Cible", log.target],
          ["Type de cible", targetTypeLabel(log.targetType)],
          ["Résultat", log.result === "SUCCESS" ? "Réussi" : "Échec"],
          ["Pays", log.country ? <span key="c" className="inline-flex items-center gap-2"><CountryFlag code={log.country.code} />{log.country.name}</span> : "Global"],
        ]} />
        {detail && (
          <section>
            <h3 className="mb-1 text-sm font-semibold text-slate-900">Détail</h3>
            <p className="whitespace-pre-wrap text-sm text-slate-700">{detail}</p>
          </section>
        )}
        <Rows rows={[
          ["Adresse IP", log.ipAddress],
          ["Identifiant de requête", log.requestId],
        ]} />
        <div className="flex justify-end border-t border-slate-200 pt-4"><Button variant="outline" onClick={onClose}>Fermer</Button></div>
      </div>
    </Dialog>
  );
}

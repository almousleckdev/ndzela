"use client";

import Link from "next/link";
import { Card, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { useAsync } from "@/hooks/use-async";
import { formatFcfa } from "@/lib/money";
import { usePermissions } from "@/features/access/hooks/use-permissions";
import { PERMISSIONS } from "@/features/access/lib/permissions";
import { contractsService } from "@/features/contracts/services/contracts.service";
import { driversService } from "@/features/drivers/services/drivers.service";
import { paymentsService } from "@/features/payments/services/payments.service";

const date = (iso: string) => new Date(iso).toLocaleDateString("fr-FR");
const STATUS: Record<string, string> = { ACTIVE: "En cours", TERMINATED: "Clôturé", COMPLETED: "Terminé" };

// Every contract this vehicle has had, newest first, with the driver on each and what was paid: what stays
// once a driver resigns or the car moves to someone else.
export function VehicleHistoryCard({ vehicleId }: { vehicleId: string }) {
  const { can } = usePermissions();
  const seesPayments = can(PERMISSIONS.PAYMENTS_READ);
  const history = useAsync(async () => {
    const contracts = await contractsService.ofVehicle(vehicleId);
    const driverIds = [...new Set(contracts.map((c) => c.driverId))];
    const drivers = await Promise.all(driverIds.map((id) => driversService.get(id).catch(() => null)));
    const summaries = seesPayments ? await Promise.all(contracts.map((c) => paymentsService.contractSummary(c.id).catch(() => null))) : contracts.map(() => null);
    return contracts.map((contract, i) => ({ contract, driver: drivers[driverIds.indexOf(contract.driverId)], summary: summaries[i] }));
  }, [vehicleId, seesPayments]);

  return (
    <Card>
      <CardTitle>Chauffeurs et contrats précédents</CardTitle>
      {history.isLoading && !history.data ? <Skeleton className="h-16 w-full" /> : !history.data || history.data.length === 0 ? (
        <p className="text-sm text-slate-500">Aucun contrat pour ce véhicule.</p>
      ) : (
        <ul className="divide-y divide-slate-100 text-sm">
          {history.data.map(({ contract, driver, summary }) => (
            <li key={contract.id} className="space-y-1 py-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <Link href={`/contracts/${contract.id}`} className="font-medium text-primary hover:underline">{contract.contractNumber}</Link>
                <span className="text-xs text-slate-500">{STATUS[contract.status] ?? contract.status}</span>
              </div>
              <p className="text-slate-700">{driver ? `${driver.personal.lastName} ${driver.personal.firstName}` : "Chauffeur indisponible"}</p>
              <p className="text-xs text-slate-500">
                Du {date(contract.startDate)} {contract.endedAt ? `au ${date(contract.endedAt)}` : contract.endDate ? `(fin prévue ${date(contract.endDate)})` : "(contrat ouvert, sans date de fin)"} · loyer {formatFcfa(contract.dailyRent)}
                {contract.endReason ? ` · motif : ${contract.endReason}` : ""}
              </p>
              {summary && <p className="text-xs text-slate-500">{summary.paidDays} jour{summary.paidDays > 1 ? "s" : ""} payé{summary.paidDays > 1 ? "s" : ""} · {formatFcfa(summary.paidAmount)} au total{summary.unpaidDays > 0 ? ` · ${summary.unpaidDays} impayé${summary.unpaidDays > 1 ? "s" : ""}` : ""}</p>}
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}

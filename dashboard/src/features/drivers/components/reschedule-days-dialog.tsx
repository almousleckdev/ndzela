"use client";

import { formatRentDayWithYear } from "@/features/payments/lib/payment-labels";
import { paymentsService } from "@/features/payments/services/payments.service";
import { RentDaysDialog, type RentDaysDialogProps } from "./rent-days-dialog";

// Staff push late rent days to the end of the contract (rééchelonner); a pushed day can be put back.
export function RescheduleDaysDialog({ driverId, driverName, onClose, onSaved }: RentDaysDialogProps & { driverName: string }) {
  return (
    <RentDaysDialog
      driverId={driverId}
      onClose={onClose}
      onSaved={onSaved}
      title="Rééchelonner des jours de loyer"
      description={`${driverName} ne doit plus ces jours maintenant : ils ne sont plus comptés comme impayés et sont reportés en fin de contrat, qui est prolongé d'autant de jours ouvrés. Un report peut être annulé.`}
      emptyText="Aucun jour à rééchelonner."
      confirmLabel="Rééchelonner"
      reasonId="reschedule-reason"
      showSelectionCount
      save={(days, reason) => paymentsService.rescheduleDays(driverId, days, reason)}
      history={{
        title: "Jours déjà reportés",
        load: () => paymentsService.rescheduledDays(driverId),
        describe: (c) => `${formatRentDayWithYear(c.originalDay)} → ${formatRentDayWithYear(c.newDay)} · ${c.reason}`,
        undoLabel: "Annuler le report",
        undo: (id) => paymentsService.undoReschedule(driverId, id),
      }}
    />
  );
}

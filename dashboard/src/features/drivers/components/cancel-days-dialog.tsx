"use client";

import { formatRentDay } from "@/features/payments/lib/payment-labels";
import { paymentsService } from "@/features/payments/services/payments.service";
import { RentDaysDialog, type RentDaysDialogProps } from "./rent-days-dialog";

// Staff cancel the rent days a driver does not owe (a long suspension...); a cancelled day can be restored.
export function CancelDaysDialog({ driverId, driverName, onClose, onSaved }: RentDaysDialogProps & { driverName: string }) {
  return (
    <RentDaysDialog
      driverId={driverId}
      onClose={onClose}
      onSaved={onSaved}
      title="Annuler des jours de loyer"
      description={`${driverName} ne doit pas les jours annulés : ils ne sont plus comptés comme impayés ni proposés au paiement. Un jour annulé peut être rétabli.`}
      emptyText="Aucun jour à annuler."
      confirmLabel="Annuler les jours"
      reasonId="cancel-reason"
      save={(days, reason) => paymentsService.cancelDays(driverId, days, reason)}
      history={{
        title: "Jours déjà annulés",
        load: () => paymentsService.cancelledDays(driverId),
        describe: (c) => `${formatRentDay(c.day)} · ${c.reason}`,
        undoLabel: "Rétablir",
        undo: (id) => paymentsService.restoreDay(driverId, id),
      }}
    />
  );
}

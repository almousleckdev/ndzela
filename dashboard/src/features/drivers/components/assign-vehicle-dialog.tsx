"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { FormField } from "@/components/ui/form-field";
import { SelectField } from "@/components/ui/select-field";
import { useAsync } from "@/hooks/use-async";
import { useFetch } from "@/hooks/use-fetch";
import { useToast } from "@/hooks/use-toast";
import { getErrorMessage } from "@/lib/errors";
import { ContractRecap } from "@/features/contracts/components/contract-recap";
import { contractDailyRentSchema, DEFAULT_DEPOSIT, depositSchema } from "@/features/contracts/schemas";
import { driversService } from "@/features/drivers/services/drivers.service";
import { vehiclePickerLabel } from "@/features/vehicles/lib/vehicle-type";
import { vehiclesService } from "@/features/vehicles/services/vehicles.service";
import type { Driver } from "@/features/drivers/types";

// Gives an available vehicle to a driver who has none.
export function AssignVehicleDialog({ driver, onClose, onSaved }: { driver: Driver; onClose: () => void; onSaved: () => void }) {
  const { addToast } = useToast();
  const vehicles = useFetch(() => vehiclesService.list({ status: "AVAILABLE", q: "", page: 0, size: 100 }));
  const [vehicleId, setVehicleId] = useState("");
  const [deposit, setDeposit] = useState(DEFAULT_DEPOSIT);
  const [dailyRent, setDailyRent] = useState("");
  const [isSaving, setIsSaving] = useState(false);
  const items = vehicles.data?.items ?? [];
  // A driver whose car was taken keeps his contract: the new car continues it.
  const keeps = Boolean(driver.contract);
  // Carrying a used vehicle's elapsed days over is automatic (ADR-0058): no staff choice, just display.
  const usage = useAsync(() => (!keeps && vehicleId ? vehiclesService.usage(vehicleId) : Promise.resolve(null)), [keeps, vehicleId]);
  const usedDays = usage.data?.usedDays ?? 0;
  const rentValid = dailyRent.trim() === "" || contractDailyRentSchema.safeParse(dailyRent).success;

  const save = async () => {
    if (!vehicleId || (!keeps && (!depositSchema.safeParse(deposit).success || !rentValid))) return;
    setIsSaving(true);
    try {
      await driversService.assignVehicle(driver.id, vehicleId, keeps ? Math.max(driver.contract?.deposit ?? 1, 1) : Number(deposit), !keeps && dailyRent.trim() !== "" ? Number(dailyRent) : null);
      addToast({ title: "Succès", description: keeps ? "Véhicule affecté : le contrat continue." : "Véhicule affecté et contrat créé.", type: "success" });
      onSaved();
    } catch (error) {
      addToast({ title: "Erreur", description: getErrorMessage(error, "Impossible d'affecter le véhicule."), type: "error" });
      setIsSaving(false);
    }
  };

  return (
    <Dialog isOpen onClose={onClose} title="Affecter un véhicule" description={`${driver.personal.lastName} ${driver.personal.firstName}`}>
      <div className="space-y-4">
        <SelectField label="Véhicule disponible" value={vehicleId} onChange={(event) => setVehicleId(event.target.value)}
          placeholder={items.length === 0 ? "Aucun véhicule disponible" : "Choisir un véhicule"}
          options={items.map((vehicle) => ({ value: vehicle.id, label: vehiclePickerLabel(vehicle) }))} />
        {keeps ? <p className="text-sm text-slate-600">Le contrat {driver.contract?.contractNumber} continue avec ce véhicule, sans repartir de zéro.</p> : (
          <>
            <FormField label="Caution (FCFA) *" inputMode="numeric" hint="Un nouveau contrat est créé avec ce véhicule." value={deposit} onChange={(event) => setDeposit(event.target.value)}
              error={depositSchema.safeParse(deposit).success ? undefined : "Montant invalide"} />
            <FormField label="Loyer journalier (FCFA)" inputMode="numeric" hint="Laissez vide pour reprendre le loyer actuel du véhicule." value={dailyRent}
              onChange={(event) => setDailyRent(event.target.value)} error={rentValid ? undefined : "Montant invalide"} />
          </>
        )}
        {!keeps && usedDays > 0 && (
          <p className="text-sm text-slate-600">Ce véhicule a déjà été utilisé {usedDays} jours ouvrés. Le nouveau contrat reprend automatiquement à partir du jour suivant.</p>
        )}
        {!keeps && <ContractRecap vehicleId={vehicleId} deposit={deposit} usedDays={usedDays} dailyRent={dailyRent.trim() === "" ? null : Number(dailyRent)} />}
        <div className="flex justify-end gap-3 border-t border-slate-200 pt-4">
          <Button variant="outline" onClick={onClose}>Annuler</Button>
          <Button onClick={save} isLoading={isSaving} disabled={!vehicleId || (!keeps && (!depositSchema.safeParse(deposit).success || !rentValid))}>Affecter</Button>
        </div>
      </div>
    </Dialog>
  );
}

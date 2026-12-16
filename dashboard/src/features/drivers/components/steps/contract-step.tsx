"use client";

import { useEffect } from "react";
import type { UseFormReturn } from "react-hook-form";
import { Checkbox } from "@/components/ui/checkbox";
import { FormField } from "@/components/ui/form-field";
import { useAsync } from "@/hooks/use-async";
import { formatFcfa, formatFcfaOrDash } from "@/lib/money";
import { ContractRecap } from "@/features/contracts/components/contract-recap";
import type { Contract } from "@/features/contracts/types";
import type { DriverFormValues } from "@/features/drivers/schemas/driver";
import { vehiclesService } from "@/features/vehicles/services/vehicles.service";
import type { Vehicle } from "@/features/vehicles/types";

interface ContractStepProps {
  form: UseFormReturn<DriverFormValues>;
  // The vehicle currently chosen in the car-selection step, to shape the deposit field below.
  vehicle?: Vehicle | null;
  // Present when editing a driver who has an active contract
  existing?: Contract;
  updateExisting?: boolean;
  onToggleUpdate?: (value: boolean) => void;
  // The start date can be corrected until a payment, a waiver or an incident is recorded
  startDate?: string;
  onStartDateChange?: (value: string) => void;
}

const day = (iso: string) => new Date(`${iso}T00:00:00`).toLocaleDateString("fr-FR", { day: "numeric", month: "long", year: "numeric" });

// Mali's moto deposit is server-fixed at this amount; Mali's car has no deposit at all. Either way the
// server never trusts a client-sent deposit for Mali, so a hidden/fixed field only needs a valid,
// harmless value for the form's own validation.
const MALI_MOTO_DEPOSIT = "23700";
const NO_DEPOSIT_PLACEHOLDER = "1";

function depositMode(vehicle?: Vehicle | null): "editable" | "fixed" | "hidden" {
  if (!vehicle || vehicle.country?.code !== "ML") return "editable";
  return vehicle.vehicleType === "MOTO" ? "fixed" : "hidden";
}

// Step 4.
export function ContractStep({ form, vehicle, existing, updateExisting, onToggleUpdate, startDate, onStartDateChange }: ContractStepProps) {
  const { register, formState, watch, setValue } = form;
  const mode = depositMode(vehicle);
  const vehicleId = watch("vehicleId");
  // Carrying a used vehicle's elapsed days over is automatic (ADR-0058): no staff choice, just display.
  const usage = useAsync(() => (vehicleId ? vehiclesService.usage(vehicleId) : Promise.resolve(null)), [vehicleId]);
  const usedDays = usage.data?.usedDays ?? 0;

  useEffect(() => {
    if (mode === "fixed") setValue("contract.deposit", MALI_MOTO_DEPOSIT, { shouldValidate: true });
    else if (mode === "hidden") setValue("contract.deposit", NO_DEPOSIT_PLACEHOLDER, { shouldValidate: true });
  }, [mode, setValue]);

  if (existing) {
    const rows: [string, string][] = [
      ["Numéro", existing.contractNumber],
      ["Fin prévue", existing.endDate ? day(existing.endDate) : "-"],
      ["Loyer journalier", formatFcfa(existing.dailyRent)],
      ["Prix total du véhicule", formatFcfaOrDash(existing.totalPrice)],
      ["Révision", existing.revision === 0 ? "Contrat d'origine" : `Mis à jour ${existing.revision} fois`],
    ];
    return (
      <div className="space-y-6">
        <dl className="divide-y divide-slate-100 rounded-lg border border-slate-200">
          {rows.map(([label, value]) => (
            <div key={label} className="flex justify-between gap-4 px-4 py-2.5 text-sm"><dt className="text-slate-500">{label}</dt><dd className="text-right font-medium text-slate-900">{value}</dd></div>
          ))}
        </dl>
        <FormField label="Date de début" type="date" min={new Date().toISOString().slice(0, 10)} value={startDate ?? existing.startDate} onChange={(event) => onStartDateChange?.(event.target.value)}
          hint={`Début actuel : ${day(existing.startDate)}. Modifiable seulement tant qu'aucun paiement, abandon de loyer ou incident n'est enregistré ; la date de fin suit (${existing.billableDays.toLocaleString("fr-FR")} jours ouvrés).`} />
        <Checkbox label="Mettre à jour le contrat avec ces informations" description="Les informations du chauffeur et du véhicule imprimées dans le contrat sont remplacées par les valeurs actuelles. Le numéro, les dates et le loyer ne changent pas."
          checked={Boolean(updateExisting)} onChange={(event) => onToggleUpdate?.(event.target.checked)} />
        {updateExisting && mode === "editable" && (
          <FormField label="Caution (FCFA) *" inputMode="numeric" hint="Modifiez-la seulement si elle a changé." error={formState.errors.contract?.deposit?.message} {...register("contract.deposit")} />
        )}
        {updateExisting && mode === "fixed" && (
          <FormField label="Caution (FCFA)" inputMode="numeric" disabled value={MALI_MOTO_DEPOSIT} hint="Fixée par le contrat moto, non modifiable." />
        )}
        <p className="text-xs text-slate-500">Après l&apos;enregistrement, le contrat mis à jour s&apos;affiche pour impression.</p>
      </div>
    );
  }

  const dailyRentValue = watch("contract.dailyRent");
  const todayIso = new Date().toISOString().slice(0, 10);
  const maxStartIso = (() => { const d = new Date(); d.setDate(d.getDate() + 90); return d.toISOString().slice(0, 10); })();

  return (
    <div className="space-y-6">
      {mode === "editable" && (
        <FormField label="Caution (FCFA) *" inputMode="numeric" hint="Dépôt de garantie versé par le chauffeur."
          error={formState.errors.contract?.deposit?.message} {...register("contract.deposit")} />
      )}
      {mode === "fixed" && (
        <FormField label="Caution (FCFA)" inputMode="numeric" disabled value={MALI_MOTO_DEPOSIT} hint="Caution fixée par le contrat moto, non modifiable." />
      )}
      <FormField label="Loyer journalier (FCFA)" inputMode="numeric" placeholder={vehicle ? formatFcfa(vehicle.dailyRent) : "Loyer du véhicule"}
        hint="Laissez vide pour reprendre le loyer actuel du véhicule. Il varie selon le pays et peut changer d'un contrat à l'autre sans modifier le véhicule."
        error={formState.errors.contract?.dailyRent?.message} {...register("contract.dailyRent")} />
      {usedDays > 0 && (
        <p className="text-sm text-slate-600">Ce véhicule a déjà été utilisé {usedDays} jours ouvrés. Le nouveau contrat reprend automatiquement à partir du jour suivant.</p>
      )}
      <FormField label="Date de début" type="date" min={todayIso} max={maxStartIso} value={startDate || todayIso} onChange={(event) => onStartDateChange?.(event.target.value)}
        hint="Laissez sur aujourd'hui pour un contrat qui démarre dès la création, ou choisissez une date future (jusqu'à 90 jours) si le chauffeur ne prend le véhicule que plus tard." />
      <div>
        <h3 className="mb-2 text-sm font-semibold text-slate-900">Récapitulatif financier</h3>
        <ContractRecap vehicleId={watch("vehicleId")} deposit={watch("contract.deposit")} usedDays={usedDays} dailyRent={dailyRentValue.trim() === "" ? null : Number(dailyRentValue)} startDate={startDate || null} />
      </div>
      <p className="text-xs text-slate-500">Après la création du compte, le contrat en français s&apos;affiche pour impression.</p>
    </div>
  );
}

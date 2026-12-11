"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { FormField } from "@/components/ui/form-field";
import { useToast } from "@/hooks/use-toast";
import { getErrorMessage } from "@/lib/errors";
import { formatFcfa } from "@/lib/money";
import { depositSchema } from "@/features/contracts/schemas";
import { driversService } from "@/features/drivers/services/drivers.service";
import type { Driver } from "@/features/drivers/types";

interface CorrectRentDialogProps {
  driver: Driver;
  onClose: () => void;
  onSaved: () => void;
}

// Fixes a signed contract's daily rent when it was entered wrong at creation (contracts:correct_rent).
// Forward-only: every day already recorded before today keeps its old rent and its paid/unpaid status;
// only today and later use the corrected one.
export function CorrectRentDialog({ driver, onClose, onSaved }: CorrectRentDialogProps) {
  const { addToast } = useToast();
  const [dailyRent, setDailyRent] = useState("");
  const [isSaving, setIsSaving] = useState(false);
  const valid = depositSchema.safeParse(dailyRent).success;
  const current = driver.contract?.dailyRent ?? 0;

  const save = async () => {
    if (!driver.contract || !valid) return;
    setIsSaving(true);
    try {
      await driversService.correctRent(driver.id, Number(dailyRent));
      addToast({ title: "Succès", description: "Loyer corrigé à partir d'aujourd'hui.", type: "success" });
      onSaved();
    } catch (error) {
      addToast({ title: "Erreur", description: getErrorMessage(error, "La correction a échoué."), type: "error" });
      setIsSaving(false);
    }
  };

  return (
    <Dialog isOpen onClose={onClose} title="Corriger le loyer journalier"
      description={`${driver.personal.lastName} ${driver.personal.firstName}, contrat ${driver.contract?.contractNumber ?? ""}. Loyer actuel : ${formatFcfa(current)}. La correction ne s'applique qu'à partir d'aujourd'hui : les jours déjà enregistrés gardent l'ancien loyer et leur statut payé/impayé.`}>
      <FormField label="Nouveau loyer journalier (FCFA) *" inputMode="numeric" value={dailyRent} onChange={(event) => setDailyRent(event.target.value)}
        error={dailyRent.trim() !== "" && !valid ? "Montant invalide (chiffres uniquement, supérieur à 0)" : undefined} />
      <div className="flex justify-end gap-3 border-t border-slate-200 pt-4">
        <Button variant="outline" onClick={onClose} disabled={isSaving}>Annuler</Button>
        <Button onClick={save} isLoading={isSaving} disabled={!valid}>Corriger</Button>
      </div>
    </Dialog>
  );
}

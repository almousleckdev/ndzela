"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { ExternalLink, MessageCircle, Trash2, UserPlus } from "lucide-react";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog } from "@/components/ui/dialog";
import { Badge } from "@/components/ui/badge";
import { useToast } from "@/hooks/use-toast";
import { getErrorMessage } from "@/lib/errors";
import { formatDateTime } from "@/lib/time";
import { whatsappLink } from "@/lib/whatsapp";
import { usePermissions } from "@/features/access/hooks/use-permissions";
import { PERMISSIONS } from "@/features/access/lib/permissions";
import { DecisionForm } from "@/features/inquiries/components/decision-form";
import { DecisionSummary } from "@/features/inquiries/components/decision-summary";
import { useResendDecision } from "@/features/inquiries/components/use-resend";
import { emailToast } from "@/features/inquiries/lib/email-toast";
import { APPLICATION_STATUS_BADGE, APPLICATION_STATUS_LABELS } from "@/features/inquiries/lib/labels";
import { inquiriesService } from "@/features/inquiries/services/inquiries.service";
import type { Application, ApplicationDecision, ApplicationFileKind } from "@/features/inquiries/types";

const FILES: { kind: ApplicationFileKind; label: string }[] = [
  { kind: "photo", label: "Photo" },
  { kind: "licence", label: "Permis de conduire" },
  { kind: "id", label: "Pièce d'identité" },
  { kind: "seeg-receipt", label: "Quittance SEEG" },
  { kind: "address-proof", label: "Casier judiciaire" },
  { kind: "cv", label: "CV" },
];

function Row({ label, value }: { label: string; value: string | null }) {
  return <div className="flex justify-between gap-4 py-1.5 text-sm"><dt className="text-muted">{label}</dt><dd className="text-right font-medium">{value || "-"}</dd></div>;
}

interface ApplicationDialogProps {
  application: Application;
  onClose: () => void;
  onSaved: () => void;
  onDeleted: () => void;
}

// One application
export function ApplicationDialog({ application, onClose, onSaved, onDeleted }: ApplicationDialogProps) {
  const { can } = usePermissions();
  const router = useRouter();
  const { addToast } = useToast();
  const [isSaving, setIsSaving] = useState(false);
  const [error, setError] = useState<string>();
  const [confirmingDelete, setConfirmingDelete] = useState(false);
  const [isDeleting, setIsDeleting] = useState(false);
  const { sending, resend } = useResendDecision(onSaved);

  const deleteApplication = async () => {
    setIsDeleting(true);
    try {
      await inquiriesService.deleteApplication(application.id);
      addToast({ title: "Succès", description: "Candidature supprimée.", type: "success" });
      onDeleted();
    } catch (failure) {
      addToast({ title: "Erreur", description: getErrorMessage(failure, "Impossible de supprimer la candidature."), type: "error" });
      setIsDeleting(false);
      setConfirmingDelete(false);
    }
  };

  const open = async (kind: ApplicationFileKind) => {
    try {
      window.open(URL.createObjectURL(await inquiriesService.applicationFile(application.id, kind)), "_blank", "noopener");
    } catch (failure) {
      addToast({ title: "Erreur", description: getErrorMessage(failure, "Impossible d'ouvrir le document."), type: "error" });
    }
  };

  const save = async (decision: ApplicationDecision, sendsEmail: boolean) => {
    setIsSaving(true);
    setError(undefined);
    try {
      const saved = await inquiriesService.updateApplication(application.id, decision);
      addToast(sendsEmail || (saved.emailStatus === "NO_EMAIL" && decision.status !== application.status) ? emailToast(saved.emailStatus) : { title: "Succès", description: "Candidature mise à jour.", type: "success" });
      onSaved();
    } catch (failure) {
      setError(getErrorMessage(failure, "Impossible de mettre à jour la candidature."));
      setIsSaving(false);
    }
  };

  return (
    <>
    <Dialog isOpen onClose={onClose} title={`${application.firstName} ${application.lastName}`} description={`Reçue le ${formatDateTime(application.createdAt)}`} className="max-w-xl">
      <div className="space-y-5">
        <div className="flex items-center justify-between">
          <Badge variant={APPLICATION_STATUS_BADGE[application.status]}>{APPLICATION_STATUS_LABELS[application.status]}</Badge>
          <a href={whatsappLink(application.phone)} target="_blank" rel="noopener noreferrer" className="inline-flex items-center gap-2 text-sm font-medium text-green-700 hover:underline"><MessageCircle className="h-4 w-4" /> WhatsApp</a>
        </div>
        {application.status === "ACCEPTED" && can(PERMISSIONS.DRIVERS_CREATE) && (
          <Button onClick={() => router.push(`/drivers/new?fromApplication=${application.id}`)}><UserPlus className="mr-2 h-4 w-4" /> Créer le chauffeur</Button>
        )}
        <dl className="divide-y divide-slate-100">
          <Row label="Téléphone" value={application.phone} />
          <Row label="E-mail" value={application.email} />
          <Row label="Date de naissance" value={application.birthDate} />
          <Row label="Ville" value={application.city} />
          <Row label="Adresse" value={application.address} />
          <Row label="Numéro du permis" value={application.licenceNumber} />
          <Row label="Expérience de conduite" value={application.drivingExperienceYears === null ? null : `${application.drivingExperienceYears} ans`} />
        </dl>
        <DecisionSummary application={application} sending={sending !== null} onResend={can(PERMISSIONS.INQUIRIES_MANAGE) ? () => resend(application.id) : undefined} />
        {application.message && <p className="rounded-lg bg-slate-50 p-3 text-sm">{application.message}</p>}

        <div>
          <p className="mb-2 text-sm font-medium">Documents</p>
          <div className="flex flex-wrap gap-2">
            {FILES.filter((file) => (file.kind !== "address-proof" || application.hasAddressProof) && (file.kind !== "seeg-receipt" || application.hasSeegReceipt) && (file.kind !== "cv" || application.hasCv)).map((file) => (
              <Button key={file.kind} variant="outline" size="sm" onClick={() => open(file.kind)}><ExternalLink className="mr-2 h-3.5 w-3.5" />{file.label}</Button>
            ))}
          </div>
        </div>

        {can(PERMISSIONS.INQUIRIES_MANAGE) && (
          <DecisionForm application={application} saving={isSaving} serverError={error} onSave={save}>
            <Button variant="ghost" className="text-red-600 hover:bg-red-50 hover:text-red-700" onClick={() => setConfirmingDelete(true)} disabled={isSaving}>
              <Trash2 className="mr-2 h-4 w-4" /> Supprimer
            </Button>
          </DecisionForm>
        )}
      </div>
    </Dialog>
    <ConfirmDialog isOpen={confirmingDelete} onClose={() => setConfirmingDelete(false)} onConfirm={deleteApplication} isLoading={isDeleting} destructive
      title="Supprimer cette candidature ?" description={`${application.firstName} ${application.lastName} et ses documents seront supprimés définitivement.`}
      confirmText="Supprimer" cancelText="Annuler" />
    </>
  );
}

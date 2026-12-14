import { AlertTriangle, MessageCircle } from "lucide-react";
import { Button } from "@/components/ui/button";
import { formatDateTime } from "@/lib/time";
import { whatsappLink } from "@/lib/whatsapp";
import { EmailBadge } from "@/features/inquiries/components/email-badge";
import { decisionText } from "@/features/inquiries/lib/decision-email";
import type { Application } from "@/features/inquiries/types";

const NOTES = {
  FAILED: "L'e-mail n'est pas parti : le candidat n'a pas reçu cette réponse.",
  UNVERIFIED: "Réponse enregistrée avant le suivi des envois : on ne sait pas si l'e-mail est parti.",
  NO_EMAIL: "Rien n'a été envoyé par e-mail : prévenez le candidat par WhatsApp ou par téléphone.",
};

// The answer on file, what happened to its e-mail, and the ways to send it again
export function DecisionSummary({ application, sending, onResend }: { application: Application; sending: boolean; onResend?: () => void }) {
  const { status, emailStatus } = application;
  if (status !== "CONTACTED" && status !== "ACCEPTED" && status !== "REJECTED") return null;
  const text = decisionText(application.firstName, status, application.interviewAt, application.candidateMessage ?? "");
  const tone = status === "REJECTED" ? "border-red-200 bg-red-50/50" : status === "ACCEPTED" ? "border-emerald-200 bg-emerald-50/50" : "border-amber-200 bg-amber-50/50";
  return (
    <div className={`space-y-2 rounded-lg border p-3 text-sm ${tone}`}>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="font-medium">Réponse au candidat</p>
        {emailStatus !== "NONE" && <EmailBadge status={emailStatus} />}
      </div>
      <p className="whitespace-pre-line break-words text-slate-700">{text}</p>
      {emailStatus === "SENT" && application.emailedAt && <p className="text-xs text-slate-500">E-mail accepté par le service d&apos;envoi le {formatDateTime(application.emailedAt)}.</p>}
      {(emailStatus === "FAILED" || emailStatus === "UNVERIFIED" || emailStatus === "NO_EMAIL") && (
        <p className="flex items-start gap-2 text-amber-800"><AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />{NOTES[emailStatus]}</p>
      )}
      <div className="flex flex-wrap items-center gap-3">
        {onResend && application.email && <Button size="sm" variant="outline" onClick={onResend} isLoading={sending}>Renvoyer l&apos;e-mail</Button>}
        <a href={whatsappLink(application.phone, text)} target="_blank" rel="noopener noreferrer" className="inline-flex items-center gap-2 font-medium text-green-700 hover:underline"><MessageCircle className="h-4 w-4" /> Envoyer par WhatsApp</a>
      </div>
    </div>
  );
}

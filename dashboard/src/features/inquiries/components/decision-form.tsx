"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Label } from "@/components/ui/label";
import { SelectField } from "@/components/ui/select-field";
import { toOptions } from "@/lib/options";
import { DecisionFields } from "@/features/inquiries/components/decision-fields";
import { EmailPreview } from "@/features/inquiries/components/email-preview";
import { FIELD } from "@/features/inquiries/components/field-styles";
import { changesAnswer, decides, decisionText, toLocalInput } from "@/features/inquiries/lib/decision-email";
import { APPLICATION_STATUS_LABELS } from "@/features/inquiries/lib/labels";
import type { Application, ApplicationDecision, ApplicationStatus } from "@/features/inquiries/types";

const STATUS_OPTIONS = toOptions(APPLICATION_STATUS_LABELS);

interface DecisionFormProps {
  application: Application;
  saving: boolean;
  serverError?: string;
  onSave: (decision: ApplicationDecision, sendsEmail: boolean) => void;
  children?: React.ReactNode;
}

// The follow-up of one application. Interview details and refusal reason are two separate drafts.
export function DecisionForm({ application, saving, serverError, onSave, children }: DecisionFormProps) {
  const saved = (status: ApplicationStatus) => (application.status === status ? application.candidateMessage ?? "" : "");
  const [status, setStatus] = useState<ApplicationStatus>(application.status);
  const [note, setNote] = useState(application.staffNote ?? "");
  const [interview, setInterview] = useState(application.interviewAt ? toLocalInput(application.interviewAt) : "");
  const [messages, setMessages] = useState({ CONTACTED: saved("CONTACTED"), ACCEPTED: saved("ACCEPTED"), REJECTED: saved("REJECTED") });
  const [error, setError] = useState<string>();

  const message = status === "CONTACTED" || status === "ACCEPTED" || status === "REJECTED" ? messages[status] : "";
  const interviewAt = status === "CONTACTED" && interview ? new Date(interview).toISOString() : undefined;
  const decision: ApplicationDecision = { status, note, interviewAt, candidateMessage: decides(status) ? message : undefined };
  const changed = changesAnswer(application, decision);
  const sendsEmail = changed && application.email !== null;

  const submit = () => {
    if (status === "CONTACTED" && (!interviewAt || (changed && new Date(interviewAt) <= new Date()))) return setError("Choisissez une date et une heure d'entretien à venir.");
    if (status === "REJECTED" && !message.trim()) return setError("Indiquez le motif du refus : le candidat le lira.");
    onSave(decision, sendsEmail);
  };

  return (
    <div className="space-y-4 border-t border-slate-200 pt-4">
      <SelectField label="Suivi" options={STATUS_OPTIONS} value={status} onChange={(event) => { setStatus(event.target.value as ApplicationStatus); setError(undefined); }} />
      {(status === "CONTACTED" || status === "ACCEPTED" || status === "REJECTED") && (
        <>
          <DecisionFields status={status} interview={interview} onInterview={(next) => { setInterview(next); setError(undefined); }}
            message={message} onMessage={(next) => { setMessages({ ...messages, [status]: next }); setError(undefined); }} />
          {application.email
            ? <EmailPreview to={application.email} text={decisionText(application.firstName, status, interviewAt ?? null, message)} />
            : <p className="rounded-lg border border-amber-300 bg-amber-50 p-3 text-sm text-amber-800">Aucun e-mail ne sera envoyé : ce candidat n&apos;a pas laissé d&apos;adresse. Après l&apos;enregistrement, envoyez-lui la réponse par WhatsApp.</p>}
        </>
      )}
      <div>
        <Label htmlFor="application-note">Note interne (jamais envoyée au candidat)</Label>
        <textarea id="application-note" rows={2} maxLength={500} value={note} onChange={(event) => setNote(event.target.value)} className={FIELD} />
      </div>
      {(error ?? serverError) && <p role="alert" className="text-xs font-medium text-red-600">{error ?? serverError}</p>}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>{children}</div>
        <Button onClick={submit} isLoading={saving}>{sendsEmail ? "Enregistrer et envoyer l'e-mail" : "Enregistrer"}</Button>
      </div>
    </div>
  );
}

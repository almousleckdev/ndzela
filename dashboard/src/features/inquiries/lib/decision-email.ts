import type { Application, ApplicationDecision, ApplicationStatus } from "@/features/inquiries/types";

export type DecidingStatus = "CONTACTED" | "ACCEPTED" | "REJECTED";

export const decides = (status: ApplicationStatus): status is DecidingStatus => status === "CONTACTED" || status === "ACCEPTED" || status === "REJECTED";

// `datetime-local` wants the local time without a zone.
export function toLocalInput(iso: string): string {
  const date = new Date(iso);
  const pad = (value: number) => String(value).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

export const longDate = (iso: string) => new Date(iso).toLocaleString("fr-FR", { dateStyle: "full", timeStyle: "short" });

// The same sentences as the server's e-mail template (application-decision-email.html)
export function decisionText(name: string, status: DecidingStatus, interviewAt: string | null, message: string): string {
  const answer = status === "CONTACTED"
    ? `Votre candidature a retenu notre attention. Nous vous recevons pour un entretien le :\n${interviewAt ? longDate(interviewAt) : "(date à choisir)"}`
    : status === "ACCEPTED"
    ? "Bonne nouvelle : à l'issue de votre entretien, votre candidature est retenue. Bienvenue !"
    : "Après étude de votre dossier, nous ne pouvons pas donner suite à votre candidature pour le moment.";
  const detailsLabel = status === "CONTACTED" ? "Informations pour votre entretien :" : status === "ACCEPTED" ? "Prochaines étapes :" : "Motif :";
  const details = message.trim() ? `\n\n${detailsLabel}\n${message.trim()}` : "";
  return `Bonjour ${name},\n\n${answer}${details}`;
}

// The server e-mails a decision only when what the candidate reads changes
export function changesAnswer(application: Application, decision: ApplicationDecision): boolean {
  if (!decides(decision.status)) return false;
  const before = application.status === "CONTACTED" && application.interviewAt ? toLocalInput(application.interviewAt) : "";
  const after = decision.status === "CONTACTED" && decision.interviewAt ? toLocalInput(decision.interviewAt) : "";
  return decision.status !== application.status || (decision.candidateMessage ?? "").trim() !== (application.candidateMessage ?? "") || before !== after;
}

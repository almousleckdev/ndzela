import type { Tone } from "@/components/data-table/cells";
import type { ApplicationStatus, EmailStatus, MessageStatus } from "@/features/inquiries/types";

export const APPLICATION_STATUS_LABELS: Record<ApplicationStatus, string> = { NEW: "Nouvelle", CONTACTED: "Contacté", ACCEPTED: "Acceptée", REJECTED: "Refusée" };
export const APPLICATION_STATUS_TONE: Record<ApplicationStatus, Tone> = { NEW: "info", CONTACTED: "watch", ACCEPTED: "good", REJECTED: "bad" };
export const APPLICATION_STATUS_BADGE: Record<ApplicationStatus, "info" | "warning" | "success" | "danger"> = { NEW: "info", CONTACTED: "warning", ACCEPTED: "success", REJECTED: "danger" };
export const APPLICATION_ROW_TONE: Record<ApplicationStatus, string | undefined> = { NEW: undefined, CONTACTED: undefined, ACCEPTED: "bg-emerald-50/60", REJECTED: "bg-red-50/60" };
export const APPLICATION_ROW_MARKER: Record<ApplicationStatus, string> = { NEW: "bg-sky-600", CONTACTED: "bg-amber-500", ACCEPTED: "bg-emerald-600", REJECTED: "bg-red-600" };
export const EMAIL_STATUS_LABELS: Record<Exclude<EmailStatus, "NONE">, string> = { SENT: "E-mail envoyé", FAILED: "Échec d'envoi", NO_EMAIL: "Pas d'e-mail", UNVERIFIED: "Envoi non vérifié" };
export const EMAIL_STATUS_BADGE: Record<Exclude<EmailStatus, "NONE">, "success" | "danger" | "warning" | "neutral"> = { SENT: "success", FAILED: "danger", NO_EMAIL: "warning", UNVERIFIED: "neutral" };
export const MESSAGE_STATUS_LABELS: Record<MessageStatus, string> = { NEW: "Nouveau", HANDLED: "Traité" };
export const MESSAGE_STATUS_TONE: Record<MessageStatus, Tone> = { NEW: "info", HANDLED: "good" };

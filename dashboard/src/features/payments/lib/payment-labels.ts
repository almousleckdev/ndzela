import type { ArrearsLevel, DayStatus, EntryType, PaymentMethod, TransactionStatus } from "@/features/payments/types";
import type { Tone } from "@/components/data-table/cells";

export const METHOD_LABELS: Record<PaymentMethod, string> = {
  CASH: "Espèces",
  AIRTEL_MONEY: "Airtel Money",
  MOOV_MONEY: "Moov Money",
  ORANGE_MONEY: "Orange Money",
  OTHER: "Autre",
  ZELLA_WALLET: "Zella Wallet",
};

export const TRANSACTION_STATUS_LABELS: Record<TransactionStatus, string> = {
  SUCCESS: "Réussi",
  FAILED: "Échoué",
  PENDING: "En attente",
  EXPIRED: "Expiré",
  REVERSED: "Annulé",
};

export const TRANSACTION_STATUS_TONE: Record<TransactionStatus, Tone> = { SUCCESS: "good", FAILED: "bad", PENDING: "watch", EXPIRED: "neutral", REVERSED: "neutral" };

export const ENTRY_TYPE_LABELS: Record<EntryType, string> = {
  PAYMENT: "Paiement",
  REVERSAL: "Annulation",
  WAIVER: "Délai accordé",
  PENALTY: "Pénalité",
  FEE: "Frais opérateur",
};

// The level follows the number of unpaid days: 1 = Rappel, 2 = Urgent, 3 or more = Suspendu (the same as the previous platform).
export const LEVEL_LABELS: Record<ArrearsLevel, string> = {
  NONE: "À jour",
  LATE: "En retard",
  YELLOW: "Rappel",
  DARK_YELLOW: "Urgent",
  RED: "Suspendu",
};

// Badge classes per level
export const LEVEL_BADGE: Record<ArrearsLevel, string> = {
  NONE: "bg-emerald-50 text-emerald-700",
  LATE: "bg-slate-100 text-slate-700",
  YELLOW: "bg-yellow-100 text-yellow-800",
  DARK_YELLOW: "bg-red-100 text-red-700",
  RED: "bg-red-900 text-white",
};

export const DAY_STATUS_LABELS: Record<DayStatus, string> = {
  PAID_ON_TIME: "Payé à temps",
  PAID_LATE: "Payé en retard",
  UNPAID: "Impayé",
};

export const DAY_STATUS_CLASS: Record<DayStatus, string> = {
  PAID_ON_TIME: "bg-emerald-50 text-emerald-700",
  PAID_LATE: "bg-amber-100 text-amber-800",
  UNPAID: "bg-red-100 text-red-700",
};

// "2026-10-05" as "lun. 5 oct."
export const formatRentDay = (iso: string) => new Date(`${iso}T00:00:00`).toLocaleDateString("fr-FR", { weekday: "short", day: "numeric", month: "short" });
// Pushed days can land years later, so the year is shown
export const formatRentDayWithYear = (iso: string) => new Date(`${iso}T00:00:00`).toLocaleDateString("fr-FR", { weekday: "short", day: "numeric", month: "short", year: "numeric" });

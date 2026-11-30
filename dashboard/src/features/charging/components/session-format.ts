import { reasonLabel } from "@/features/charging/lib/stop-reason";
import type { ChargingSessionRow } from "@/features/charging/types";

export { reasonLabel };

// The states as the Zella app names them, in the order the filter lists them
export const SESSION_STATE_OPTIONS = [
  { value: "COMPLETED", label: "Terminée" },
  { value: "FAILED", label: "Échec" },
  { value: "ABANDONED", label: "Interrompue" },
  { value: "ACTIVE", label: "En charge" },
  { value: "STOPPING", label: "Arrêt en cours" },
  { value: "START_ACCEPTED", label: "Démarrage accepté" },
  { value: "REQUESTED", label: "Demandée" },
];

const STATUS: Record<string, string> = { ...Object.fromEntries(SESSION_STATE_OPTIONS.map((option) => [option.value, option.label])), CHARGING: "En charge", PREPARING: "Préparation", FINISHING: "Fin de charge", FAULTED: "En panne" };
export const sessionState = (row: ChargingSessionRow) => row.payment?.sessionState ?? row.status;
export const statusLabel = (status: string | null) => (status ? STATUS[status] ?? status : null);
export const isRunning = (row: ChargingSessionRow) => row.startedAt !== null && row.endedAt === null;

// A session still under way is measured up to now.
export function durationLabel(row: ChargingSessionRow): string | null {
  if (!row.startedAt) return null;
  const end = row.endedAt ? new Date(row.endedAt).getTime() : Date.now();
  const minutes = Math.max(0, Math.round((end - new Date(row.startedAt).getTime()) / 60000));
  return minutes < 60 ? `${minutes} min` : `${Math.floor(minutes / 60)} h ${String(minutes % 60).padStart(2, "0")}`;
}

// The live power while charging, the average power once finished
export function powerLabel(row: ChargingSessionRow): string | null {
  if (isRunning(row)) return row.powerKw !== null ? `${row.powerKw} kW en ce moment` : null;
  if (row.energyKwh === null || !row.durationSeconds) return null;
  return `moy. ${(row.energyKwh / (row.durationSeconds / 3600)).toFixed(1)} kW`;
}

export function batteryLabel(row: ChargingSessionRow): { primary: string; secondary?: string } | null {
  const { socBefore: before, socAfter: after } = row;
  if (after === null) return before === null ? null : { primary: `${before} %` };
  if (before === null) return { primary: `${after} %`, secondary: isRunning(row) ? "niveau actuel" : "niveau final" };
  return { primary: `${before} % → ${after} %`, secondary: after > before ? `+${after - before} %` : undefined };
}

const FREE_LABEL = { NDZELA_STAFF: "Personnel NDZela", OTHER: "Offert", FREE_SUNDAY: "Offert" } as const;

export const freeLabel = (row: ChargingSessionRow) => (row.payment?.freeCategory ? FREE_LABEL[row.payment.freeCategory] : null);

export const PAYMENT_STATE: Record<string, { label: string; variant: "success" | "warning" | "danger" | "info" | "neutral" }> = {
  CHARGED: { label: "Payé", variant: "success" },
  PENDING: { label: "En attente", variant: "info" },
  NOT_CHARGED: { label: "Non débité", variant: "danger" },
  UNDER_REVIEW: { label: "En vérification", variant: "warning" },
  REFUNDED: { label: "Remboursé", variant: "neutral" },
};

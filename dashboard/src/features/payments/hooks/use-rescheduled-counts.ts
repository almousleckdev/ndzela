import { useMemo } from "react";
import { useAsync } from "@/hooks/use-async";
import { paymentsService } from "@/features/payments/services/payments.service";

// Pushed days of the drivers on screen, asked for in one call
export function useRescheduledCounts(driverIds: string[], enabled: boolean) {
  const key = enabled ? driverIds.join(",") : "";
  const counts = useAsync(() => (key ? paymentsService.rescheduledCounts(key.split(",")) : Promise.resolve([])), [key]);
  const byDriver = useMemo(() => new Map((counts.data ?? []).map((c) => [c.driverId, c.days])), [counts.data]);
  return { byDriver, failed: Boolean(counts.error) && !counts.isLoading, reload: counts.reload };
}

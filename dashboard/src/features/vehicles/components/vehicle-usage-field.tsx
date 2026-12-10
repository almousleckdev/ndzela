"use client";

import { Checkbox } from "@/components/ui/checkbox";
import { useAsync } from "@/hooks/use-async";
import { usePermissions } from "@/features/access/hooks/use-permissions";
import { PERMISSIONS } from "@/features/access/lib/permissions";
import { vehiclesService } from "@/features/vehicles/services/vehicles.service";

// Lets staff with the permission carry a used vehicle's elapsed billable days onto a new driver's contract.
export function VehicleUsageField({ vehicleId, onCarryOverChange }: { vehicleId?: string; onCarryOverChange: (carryOver: boolean, usedDays: number) => void }) {
  const { can } = usePermissions();
  const usage = useAsync(() => (vehicleId ? vehiclesService.usage(vehicleId) : Promise.resolve(null)), [vehicleId]);

  if (!vehicleId || !usage.data || usage.data.usedDays === 0 || !can(PERMISSIONS.VEHICLES_CARRY_OVER_DAYS)) return null;

  return (
    <Checkbox
      label="Reprendre à partir du jour N+1"
      description={`Ce véhicule a déjà été utilisé ${usage.data.usedDays} jours.`}
      onChange={(event) => onCarryOverChange(event.target.checked, usage.data!.usedDays)}
    />
  );
}

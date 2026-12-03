import type { VehicleType } from "@/features/vehicles/types";

export const VEHICLE_TYPE_LABELS: Record<VehicleType, string> = {
  CAR: "Voiture",
  MOTO: "Moto",
};

export const VEHICLE_TYPE_OPTIONS = (Object.entries(VEHICLE_TYPE_LABELS) as [VehicleType, string][]).map(([value, label]) => ({ value, label }));

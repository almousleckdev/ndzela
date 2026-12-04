import type { Vehicle, VehicleType } from "@/features/vehicles/types";

export const VEHICLE_TYPE_LABELS: Record<VehicleType, string> = {
  CAR: "Voiture",
  MOTO: "Moto",
};

export const VEHICLE_TYPE_OPTIONS = (Object.entries(VEHICLE_TYPE_LABELS) as [VehicleType, string][]).map(([value, label]) => ({ value, label }));

// Leads with the vehicle's type so a car and a moto are never confused when choosing one for a driver
// (Mali's contract wording and terms differ by type).
export function vehiclePickerLabel(vehicle: Vehicle): string {
  return `${VEHICLE_TYPE_LABELS[vehicle.vehicleType]} · ${vehicle.fleetNumber} · ${vehicle.brand} ${vehicle.model} · ${vehicle.plate}`;
}

import { describe, expect, it } from "vitest";
import { vehiclePickerLabel } from "@/features/vehicles/lib/vehicle-type";
import type { Vehicle } from "@/features/vehicles/types";

const vehicle = { fleetNumber: "V-001", brand: "Toyota", model: "Corolla", plate: "AB-123-CD", vehicleType: "CAR" } as Vehicle;

describe("vehiclePickerLabel", () => {
  it("leads with the vehicle's type, so a car and a moto are never confused when choosing one for a driver", () => {
    expect(vehiclePickerLabel(vehicle)).toBe("Voiture · V-001 · Toyota Corolla · AB-123-CD");
  });

  it("says Moto for a moto", () => {
    expect(vehiclePickerLabel({ ...vehicle, vehicleType: "MOTO" })).toBe("Moto · V-001 · Toyota Corolla · AB-123-CD");
  });
});

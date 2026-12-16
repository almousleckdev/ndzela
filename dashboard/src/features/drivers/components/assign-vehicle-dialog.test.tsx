import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { AssignVehicleDialog } from "@/features/drivers/components/assign-vehicle-dialog";

const vehicle = { id: "v1", fleetNumber: "V-1", brand: "Dongfeng", model: "Berline", plate: "PL-1", vehicleType: "CAR", status: "AVAILABLE" };
const usage = vi.fn();
const assignVehicle = vi.fn();
const preview = vi.fn();

vi.mock("@/features/vehicles/services/vehicles.service", () => ({ vehiclesService: { list: () => Promise.resolve({ items: [vehicle], total: 1 }), usage: (id: string) => usage(id) } }));
vi.mock("@/features/drivers/services/drivers.service", () => ({ driversService: { assignVehicle: (...args: unknown[]) => assignVehicle(...args) } }));
vi.mock("@/features/contracts/services/contracts.service", () => ({ contractsService: { preview: (...args: unknown[]) => { preview(...args); return Promise.resolve({ startDate: "2026-01-01", endDate: null, billableDays: 1048, dailyRent: 23000, totalPrice: null, deposit: 250000 }); } } }));
vi.mock("@/features/access/hooks/use-permissions", () => ({ usePermissions: () => ({ can: () => true }) }));
vi.mock("@/hooks/use-toast", () => ({ useToast: () => ({ addToast: vi.fn() }) }));

const driver = { id: "d1", personal: { lastName: "ABA", firstName: "Paul" }, contract: null };

describe("AssignVehicleDialog", () => {
  it("carries a used vehicle's elapsed days automatically, no toggle needed", async () => {
    usage.mockResolvedValue({ usedDays: 200 });
    assignVehicle.mockResolvedValue({});
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    render(<AssignVehicleDialog driver={driver as any} onClose={vi.fn()} onSaved={vi.fn()} />);

    fireEvent.change(await screen.findByLabelText("Véhicule disponible"), { target: { value: "v1" } });
    await screen.findByText(/déjà été utilisé 200 jours ouvrés/);
    fireEvent.click(screen.getByRole("button", { name: "Affecter" }));

    await waitFor(() => expect(assignVehicle).toHaveBeenCalledWith("d1", "v1", expect.any(Number), null));
    await waitFor(() => expect(preview).toHaveBeenCalledWith("v1", expect.any(Number), 200, null, null));
  });

  it("sends the typed daily rent override to assignVehicle", async () => {
    usage.mockResolvedValue({ usedDays: 0 });
    assignVehicle.mockResolvedValue({});
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    render(<AssignVehicleDialog driver={driver as any} onClose={vi.fn()} onSaved={vi.fn()} />);

    fireEvent.change(await screen.findByLabelText("Véhicule disponible"), { target: { value: "v1" } });
    fireEvent.change(screen.getByLabelText("Loyer journalier (FCFA)"), { target: { value: "15000" } });
    fireEvent.click(screen.getByRole("button", { name: "Affecter" }));

    await waitFor(() => expect(assignVehicle).toHaveBeenCalledWith("d1", "v1", expect.any(Number), 15000));
  });
});

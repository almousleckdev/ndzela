import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi, beforeEach } from "vitest";
import { VehicleUsageField } from "@/features/vehicles/components/vehicle-usage-field";

const usage = vi.fn();
vi.mock("@/features/vehicles/services/vehicles.service", () => ({ vehiclesService: { usage: (id: string) => usage(id) } }));
const can = vi.fn();
vi.mock("@/features/access/hooks/use-permissions", () => ({ usePermissions: () => ({ can: () => can() }) }));

describe("VehicleUsageField", () => {
  beforeEach(() => {
    usage.mockReset();
    can.mockReset();
  });

  it("renders nothing when the vehicle has no prior usage", async () => {
    can.mockReturnValue(true);
    usage.mockResolvedValue({ usedDays: 0 });
    render(<VehicleUsageField vehicleId="v1" onCarryOverChange={vi.fn()} />);

    await vi.waitFor(() => expect(usage).toHaveBeenCalledWith("v1"));
    expect(screen.queryByRole("checkbox")).not.toBeInTheDocument();
  });

  it("renders nothing without the carry-over permission", async () => {
    can.mockReturnValue(false);
    usage.mockResolvedValue({ usedDays: 200 });
    render(<VehicleUsageField vehicleId="v1" onCarryOverChange={vi.fn()} />);

    await vi.waitFor(() => expect(usage).toHaveBeenCalledWith("v1"));
    expect(screen.queryByRole("checkbox")).not.toBeInTheDocument();
  });

  it("shows the used-days line and a checkbox when permitted and usedDays > 0", async () => {
    can.mockReturnValue(true);
    usage.mockResolvedValue({ usedDays: 200 });
    render(<VehicleUsageField vehicleId="v1" onCarryOverChange={vi.fn()} />);

    expect(await screen.findByRole("checkbox")).toBeInTheDocument();
    expect(screen.getByText(/200/)).toBeInTheDocument();
  });

  it("calls onCarryOverChange when the checkbox is toggled", async () => {
    can.mockReturnValue(true);
    usage.mockResolvedValue({ usedDays: 200 });
    const onCarryOverChange = vi.fn();
    render(<VehicleUsageField vehicleId="v1" onCarryOverChange={onCarryOverChange} />);

    const checkbox = await screen.findByRole("checkbox");
    fireEvent.click(checkbox);

    expect(onCarryOverChange).toHaveBeenCalledWith(true, 200);
  });
});

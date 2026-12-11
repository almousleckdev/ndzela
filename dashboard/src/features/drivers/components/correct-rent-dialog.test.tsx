import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { CorrectRentDialog } from "@/features/drivers/components/correct-rent-dialog";

const correctRent = vi.fn();
vi.mock("@/features/drivers/services/drivers.service", () => ({ driversService: { correctRent: (id: string, dailyRent: number) => correctRent(id, dailyRent) } }));
vi.mock("@/hooks/use-toast", () => ({ useToast: () => ({ addToast: vi.fn() }) }));

const driver = {
  id: "d1",
  personal: { lastName: "ABA", firstName: "Paul" },
  contract: { id: "c1", contractNumber: "NDZ-00000055", dailyRent: 10 },
};
describe("CorrectRentDialog", () => {
  it("shows the current rent and sends the new one, forward-only", async () => {
    correctRent.mockResolvedValue({});
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    render(<CorrectRentDialog driver={driver as any} onClose={vi.fn()} onSaved={vi.fn()} />);

    expect(screen.getByText(/Loyer actuel : 10 FCFA/)).toBeInTheDocument();
    expect(screen.getByText(/s'applique qu'à partir d'aujourd'hui/)).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText(/Nouveau loyer journalier/), { target: { value: "23000" } });
    fireEvent.click(screen.getByRole("button", { name: "Corriger" }));

    await waitFor(() => expect(correctRent).toHaveBeenCalledWith("d1", 23000));
  });

  it("disables Corriger until the new rent is a valid positive amount", () => {
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    render(<CorrectRentDialog driver={driver as any} onClose={vi.fn()} onSaved={vi.fn()} />);

    expect(screen.getByRole("button", { name: "Corriger" })).toBeDisabled();
    fireEvent.change(screen.getByLabelText(/Nouveau loyer journalier/), { target: { value: "0" } });
    expect(screen.getByRole("button", { name: "Corriger" })).toBeDisabled();
    fireEvent.change(screen.getByLabelText(/Nouveau loyer journalier/), { target: { value: "23000" } });
    expect(screen.getByRole("button", { name: "Corriger" })).not.toBeDisabled();
  });
});

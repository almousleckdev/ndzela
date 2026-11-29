import { render, screen, waitFor } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { DriverPaymentsCard } from "@/features/payments/components/driver-payments-card";

const account = vi.fn();
const rescheduledDays = vi.fn();
vi.mock("@/features/payments/services/payments.service", () => ({
  paymentsService: { account: (id: string) => account(id), rescheduledDays: (id: string) => rescheduledDays(id) },
}));
vi.mock("@/features/payments/components/record-payment-dialog", () => ({ RecordPaymentDialog: () => null }));
vi.mock("@/features/payments/components/incident-dialog", () => ({ IncidentDialog: () => null }));
vi.mock("@/features/payments/components/waiver-dialog", () => ({ WaiverDialog: () => null }));
vi.mock("@/features/access/hooks/use-permissions", () => ({ usePermissions: () => ({ can: () => false }) }));

describe("DriverPaymentsCard", () => {
  it("reads the payments again after an action on the driver", async () => {
    account.mockResolvedValue({ contractId: null, driverName: "ABA Paul", entries: [] });
    rescheduledDays.mockResolvedValue([]);
    const view = render(<DriverPaymentsCard driverId="d1" version={0} onChanged={vi.fn()} />);
    await screen.findByText(/Pas de contrat actif/);
    expect(account).toHaveBeenCalledTimes(1);

    view.rerender(<DriverPaymentsCard driverId="d1" version={1} onChanged={vi.fn()} />);

    await waitFor(() => expect(account).toHaveBeenCalledTimes(2));
  });
});

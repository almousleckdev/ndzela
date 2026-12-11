import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { HalfDaysPanel } from "@/features/payments/components/half-days-panel";
import type { IncidentRow } from "@/features/payments/types";

const halfDay: IncidentRow = { id: "i1", day: "2026-11-10", kind: "HALF_DAY", cause: "ELECTRICITY", hours: 4, note: null, createdBy: "Awa Admin", createdAt: "2026-11-10T08:00:00Z", cancelledAt: null };
const stop: IncidentRow = { id: "i2", day: "2026-11-15", kind: "STOP", cause: "OTHER", hours: null, note: "Panne moteur", createdBy: "Awa Admin", createdAt: "2026-11-15T08:00:00Z", cancelledAt: null };

vi.mock("@/features/payments/services/payments.service", () => ({ paymentsService: { incidents: () => Promise.resolve([halfDay, stop]) } }));
vi.mock("@/hooks/use-toast", () => ({ useToast: () => ({ addToast: vi.fn() }) }));

describe("HalfDaysPanel", () => {
  it("shows only half-day incidents, never stops, when kind is HALF_DAY", async () => {
    render(<HalfDaysPanel driverId="d1" driverName="Paul ABA" kind="HALF_DAY" canDeclare onChanged={vi.fn()} />);

    expect(await screen.findByText(/10 nov\. 2026/)).toBeInTheDocument();
    expect(screen.queryByText(/15 nov\. 2026/)).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Déclarer une demi-journée" })).toBeInTheDocument();
  });

  it("shows only stop incidents, never half-days, when kind is STOP", async () => {
    render(<HalfDaysPanel driverId="d1" driverName="Paul ABA" kind="STOP" canDeclare onChanged={vi.fn()} />);

    expect(await screen.findByText(/15 nov\. 2026/)).toBeInTheDocument();
    expect(screen.queryByText(/10 nov\. 2026/)).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Déclarer un arrêt" })).toBeInTheDocument();
  });
});

import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ContractDaysSummary } from "@/features/payments/components/contract-days-summary";
import type { DayView, IncidentRow, RescheduledDay } from "@/features/payments/types";

const rescheduledDays = vi.fn();
const incidents = vi.fn();
vi.mock("@/features/payments/services/payments.service", () => ({
  paymentsService: {
    rescheduledDays: (id: string) => rescheduledDays(id),
    incidents: (id: string) => incidents(id),
  },
}));

const day = (day: string, status: DayView["status"], amount: number): DayView => ({ day, dueAt: `${day}T12:00:00Z`, amount, status, settledAt: status === "UNPAID" ? null : `${day}T08:00:00Z` });

const days: DayView[] = [
  day("2026-12-01", "PAID_ON_TIME", 23000),
  day("2026-12-02", "PAID_ON_TIME", 23000),
  day("2026-12-03", "PAID_LATE", 11500),
  day("2026-12-04", "UNPAID", 23000),
];

const rescheduled: RescheduledDay[] = [
  { id: "r1", originalDay: "2026-11-01", newDay: "2030-01-02", reason: "Panne", rescheduledBy: "Awa Admin", rescheduledAt: "2026-11-29T08:00:00Z" },
];

const stop: IncidentRow = { id: "i1", day: "2026-11-15", kind: "STOP", cause: "OTHER", hours: null, note: null, createdBy: "Awa Admin", createdAt: "2026-11-15T08:00:00Z", cancelledAt: null };
const cancelledStop: IncidentRow = { ...stop, id: "i2", cancelledAt: "2026-11-16T08:00:00Z" };

describe("ContractDaysSummary", () => {
  beforeEach(() => {
    rescheduledDays.mockReset();
    incidents.mockReset();
    rescheduledDays.mockResolvedValue(rescheduled);
    incidents.mockResolvedValue([stop, cancelledStop]);
  });

  it("separates full days (at the daily rent) from half days (at half the daily rent)", async () => {
    render(<ContractDaysSummary driverId="d1" days={days} dailyRent={23000} paidAmount={57500} />);

    expect(await screen.findByText(/Jours pleins payés/)).toHaveTextContent("23 000 FCFA");
    expect(screen.getByText(/Jours pleins payés/).nextSibling).toHaveTextContent("2");
    expect(screen.getByText(/Demi-journées payées/)).toHaveTextContent("11 500 FCFA");
    expect(screen.getByText(/Demi-journées payées/).nextSibling).toHaveTextContent("1");
  });

  it("shows the total paid, the rescheduled count, and only active stops", async () => {
    render(<ContractDaysSummary driverId="d1" days={days} dailyRent={23000} paidAmount={57500} />);

    expect(screen.getByText("Total payé à ce jour").nextSibling).toHaveTextContent("57 500 FCFA");
    expect(await screen.findByText("Jours rééchelonnés")).toBeInTheDocument();
    expect(screen.getByText("Jours rééchelonnés").nextSibling).toHaveTextContent("1");
    expect(await screen.findByText("Arrêts de loyer déclarés")).toBeInTheDocument();
    expect(screen.getByText("Arrêts de loyer déclarés").nextSibling).toHaveTextContent("1");
  });

  it("does not crash and shows zero counts for an open-ended contract with no daily rent", () => {
    render(<ContractDaysSummary driverId="d1" days={days} dailyRent={null} paidAmount={0} />);

    expect(screen.getByText(/Jours pleins payés/).nextSibling).toHaveTextContent("0");
    expect(screen.getByText(/Demi-journées payées/).nextSibling).toHaveTextContent("0");
  });
});

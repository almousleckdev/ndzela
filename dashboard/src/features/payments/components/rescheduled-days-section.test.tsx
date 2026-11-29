import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { RescheduledDaysSection } from "@/features/payments/components/rescheduled-days-section";

const rescheduledDays = vi.fn();
vi.mock("@/features/payments/services/payments.service", () => ({
  paymentsService: { rescheduledDays: (id: string) => rescheduledDays(id) },
}));

const pushed = [
  { id: "r1", originalDay: "2026-09-30", newDay: "2030-01-02", reason: "Panne", rescheduledBy: "Awa Admin", rescheduledAt: "2026-11-29T08:00:00Z" },
  { id: "r2", originalDay: "2026-10-01", newDay: "2030-01-03", reason: "Accident", rescheduledBy: "Awa Admin", rescheduledAt: "2026-11-29T08:00:00Z" },
];

describe("RescheduledDaysSection", () => {
  beforeEach(() => {
    rescheduledDays.mockReset();
  });

  it("lists each pushed day with both dates in full, the reason and who did it", async () => {
    rescheduledDays.mockResolvedValue(pushed);
    render(<RescheduledDaysSection driverId="d1" />);

    expect(await screen.findByRole("heading", { name: "Jours rééchelonnés" })).toBeInTheDocument();
    expect(screen.getByText("2 jours")).toBeInTheDocument();
    expect(screen.getByText(/30 sept\. 2026/)).toBeInTheDocument();
    expect(screen.getByText(/2 janv\. 2030/)).toBeInTheDocument();
    expect(screen.getByText("Panne")).toBeInTheDocument();
    expect(screen.getAllByText(/Awa Admin/)).toHaveLength(2);
    expect(screen.getByText(/dernier jour reporté : jeu\. 3 janv\. 2030/i)).toBeInTheDocument();
    expect(screen.getByText(/ne changent pas/)).toBeInTheDocument();
  });

  it("shows nothing for a driver with no pushed day", async () => {
    rescheduledDays.mockResolvedValue([]);
    const { container } = render(<RescheduledDaysSection driverId="d1" />);

    await vi.waitFor(() => expect(rescheduledDays).toHaveBeenCalledWith("d1"));
    expect(container).toBeEmptyDOMElement();
  });

  it("says so when the list cannot be loaded, instead of looking like there is nothing", async () => {
    rescheduledDays.mockRejectedValue(new Error("boom"));
    render(<RescheduledDaysSection driverId="d1" />);

    expect(await screen.findByRole("alert")).toHaveTextContent("Impossible de charger les jours rééchelonnés");
  });
});

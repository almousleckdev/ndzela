import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { DriversPage } from "@/features/drivers/components/drivers-page";

const rescheduledCounts = vi.fn();
const allowed = vi.fn();
const listDrivers = vi.fn();
const driver = (id: string, lastName: string) => ({
  id, status: "ACTIVE", statusReason: null, createdAt: "2026-10-01T00:00:00Z", contract: { id: `c-${id}` }, vehicle: null, country: null,
  personal: { firstName: "Paul", lastName, email: `${id}@test.cg`, phonePrimary: "+24100000000" },
  arrears: { unpaidDays: 0, daysLeft: 1165, level: "NONE" }, leave: null, photoUrl: null,
});

vi.mock("@/config/env", () => ({ env: { NEXT_PUBLIC_API_URL: "http://localhost:8080" } }));
vi.mock("next/navigation", () => ({ useRouter: () => ({ push: vi.fn(), replace: vi.fn() }), usePathname: () => "/drivers", useSearchParams: () => new URLSearchParams() }));
vi.mock("@/features/drivers/services/drivers.service", () => ({
  driversService: {
    list: (query: unknown) => { listDrivers(query); return Promise.resolve({ items: [driver("d1", "ABA"), driver("d2", "OBAME")], total: 2 }); },
    stats: () => Promise.resolve({ total: 2, active: 2, onLeave: 0, suspended: 0, blocked: 0, inactive: 0, archived: 0, assigned: 2, withoutVehicle: 0, late: 0, rescheduled: 7 }),
    exportPath: () => "",
  },
}));
vi.mock("@/features/payments/services/payments.service", () => ({ paymentsService: { rescheduledCounts: (ids: string[]) => rescheduledCounts(ids) } }));
vi.mock("@/features/access/hooks/use-permissions", () => ({ usePermissions: () => ({ can: (permission: string) => allowed(permission) }) }));
vi.mock("@/features/access/components/require-permission", () => ({ RequirePermission: ({ children }: { children: React.ReactNode }) => <>{children}</> }));
vi.mock("@/features/drivers/components/driver-avatar", () => ({ DriverAvatar: () => null }));

const row = (name: string) => screen.getByRole("link", { name: `${name} Paul` }).closest("tr") as HTMLElement;

describe("Rééchelonné in the drivers list", () => {
  beforeEach(() => {
    rescheduledCounts.mockReset();
    listDrivers.mockReset();
    allowed.mockReset();
    allowed.mockImplementation((permission: string) => permission === "payments:read");
  });

  it("labels only the drivers with pushed days, from a single call for the page", async () => {
    rescheduledCounts.mockResolvedValue([{ driverId: "d1", days: 2 }]);
    render(<DriversPage />);

    expect(await screen.findByText("Rééchelonné · 2 jours")).toBeInTheDocument();
    expect(within(row("ABA")).getByText("Rééchelonné · 2 jours")).toBeInTheDocument();
    expect(within(row("OBAME")).queryByText(/Rééchelonné/)).toBeNull();
    expect(rescheduledCounts).toHaveBeenCalledTimes(1);
    expect(rescheduledCounts).toHaveBeenCalledWith(["d1", "d2"]);
  });

  it("warns when the labels cannot be loaded", async () => {
    rescheduledCounts.mockRejectedValue(new Error("boom"));
    render(<DriversPage />);

    expect(await screen.findByRole("alert")).toHaveTextContent("Impossible d'afficher les jours rééchelonnés");
  });

  it("does not ask when the staff member may not see payments", async () => {
    allowed.mockImplementation(() => false);
    render(<DriversPage />);

    await screen.findByRole("link", { name: "ABA Paul" });
    expect(rescheduledCounts).not.toHaveBeenCalled();
  });

  it("has a Rééchelonnés tab with its count that asks only for those drivers", async () => {
    rescheduledCounts.mockResolvedValue([]);
    render(<DriversPage />);

    fireEvent.click(await screen.findByRole("tab", { name: "Rééchelonnés (7)" }));

    await waitFor(() => expect(listDrivers).toHaveBeenLastCalledWith(expect.objectContaining({ scope: "RESCHEDULED", status: "ALL" })));
    expect(screen.getByRole("tab", { name: "Rééchelonnés (7)" })).toHaveAttribute("aria-selected", "true");
  });

  it("hides the tab from staff who may not see payments", async () => {
    allowed.mockImplementation(() => false);
    render(<DriversPage />);

    await screen.findByRole("tab", { name: "Actuels" });
    expect(screen.queryByRole("tab", { name: /Rééchelonnés/ })).toBeNull();
  });
});

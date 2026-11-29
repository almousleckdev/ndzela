import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { FreeHistoryDialog } from "@/features/free-charging/components/free-history-dialog";

const history = vi.hoisted(() => vi.fn());
vi.mock("@/features/free-charging/services/free-charging.service", () => ({ freeChargingService: { history } }));
const show = () => render(<FreeHistoryDialog driverId="d1" driverName="OBIANG Awa" onClose={vi.fn()} />);

beforeEach(() => vi.clearAllMocks());

describe("FreeHistoryDialog", () => {
  it("says how many times the driver charged free, with the totals and every charge", async () => {
    history.mockResolvedValue({
      driverId: "d1", driverName: "OBIANG Awa", total: 2, totalEnergyKwh: 30.5, firstUsedAt: "2026-11-22T13:00:00Z", lastUsedAt: "2026-11-29T13:00:00Z",
      items: [
        { sessionId: "s2", driverId: "d1", driverName: "OBIANG Awa", startedAt: "2026-11-29T13:00:00Z", energyKwh: 18, stopReason: "FREE_WINDOW_ENDED" },
        { sessionId: "s1", driverId: "d1", driverName: "OBIANG Awa", startedAt: "2026-11-22T13:00:00Z", energyKwh: 12.5, stopReason: "PowerLoss" },
      ],
    });
    show();

    expect(await screen.findByText("Recharges offertes")).toBeInTheDocument();
    expect(screen.getByTestId("free-total")).toHaveTextContent("2");
    expect(screen.getByText("30,5 kWh")).toBeInTheDocument();
    expect(screen.getByText("Première")).toBeInTheDocument();
    expect(screen.getByText("Dernière")).toBeInTheDocument();
    expect(screen.getByText("Fin du créneau gratuit")).toBeInTheDocument();
    expect(screen.getByText("Coupure d'électricité")).toBeInTheDocument();
    expect(screen.getByText(/recharges accordées après une coupure/)).toBeInTheDocument();
    expect(history).toHaveBeenCalledWith("d1");
  });

  it("says so when the driver never charged free", async () => {
    history.mockResolvedValue({ driverId: "d1", driverName: "OBIANG Awa", total: 0, totalEnergyKwh: 0, firstUsedAt: null, lastUsedAt: null, items: [] });
    show();

    expect(await screen.findByText("Ce chauffeur n'a encore utilisé aucune recharge offerte.")).toBeInTheDocument();
  });

  it("says so when the history cannot be loaded", async () => {
    history.mockRejectedValue(new Error("boom"));
    show();

    expect(await screen.findByRole("alert")).toHaveTextContent("Impossible de charger l'historique");
  });
});

import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { statusLabel } from "@/features/charging/components/session-format";
import { SessionStateFilter } from "@/features/charging/components/session-state-filter";

afterEach(cleanup);

describe("SessionStateFilter", () => {
  it("shows every state by default, then each state in French", () => {
    render(<SessionStateFilter value="" onChange={() => {}} />);

    expect((screen.getByLabelText("État de la session") as HTMLSelectElement).value).toBe("");
    expect(screen.getAllByRole("option").map((option) => option.textContent)).toEqual([
      "Tous les états", "Terminée", "Échec", "Interrompue", "En charge", "Arrêt en cours", "Démarrage accepté", "Demandée",
    ]);
  });

  it("reports the chosen state", () => {
    const onChange = vi.fn();
    render(<SessionStateFilter value="" onChange={onChange} />);

    fireEvent.change(screen.getByLabelText("État de la session"), { target: { value: "FAILED" } });

    expect(onChange).toHaveBeenCalledWith("FAILED");
  });

  it("names the states in the table in French too", () => {
    expect(statusLabel("ACTIVE")).toBe("En charge");
    expect(statusLabel("ABANDONED")).toBe("Interrompue");
    expect(statusLabel("FAILED")).toBe("Échec");
  });
});

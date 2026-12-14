import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { DecisionForm } from "@/features/inquiries/components/decision-form";
import type { Application } from "@/features/inquiries/types";

afterEach(cleanup);

const application: Application = {
  id: "1", firstName: "Jean", lastName: "Mba", phone: "+24162000000", email: "jean@example.com", birthDate: null, city: null, address: null, licenceNumber: null, message: null,
  hasAddressProof: false, hasSeegReceipt: false, hasCv: false, drivingExperienceYears: 8, status: "NEW", staffNote: null, interviewAt: null, candidateMessage: null,
  notificationFailed: false, emailStatus: "NONE", emailedAt: null, reviewedBy: null, reviewedAt: null, createdAt: "2026-11-01T10:00:00Z",
};

const choose = (value: string) => fireEvent.change(screen.getByLabelText("Suivi"), { target: { value } });
const write = (label: RegExp, value: string) => fireEvent.change(screen.getByLabelText(label), { target: { value } });
const show = (over: Partial<Application> = {}, onSave = vi.fn()) => {
  render(<DecisionForm application={{ ...application, ...over }} saving={false} onSave={onSave} />);
  return onSave;
};

describe("DecisionForm", () => {
  it("never carries the interview details over to the refusal reason", () => {
    show();
    choose("CONTACTED");
    write(/Informations pour l'entretien/, "Bureau de Louis, apportez votre permis.");
    choose("REJECTED");

    expect((screen.getByLabelText(/Motif du refus/) as HTMLTextAreaElement).value).toBe("");

    choose("CONTACTED");
    expect((screen.getByLabelText(/Informations pour l'entretien/) as HTMLTextAreaElement).value).toBe("Bureau de Louis, apportez votre permis.");
  });

  it("previews the e-mail the candidate will read", () => {
    show();
    choose("REJECTED");
    write(/Motif du refus/, "Permis trop récent.");

    const preview = screen.getByRole("region", { name: "Aperçu de l'e-mail" });
    expect(preview.textContent).toContain("jean@example.com");
    expect(preview.textContent).toContain("Bonjour Jean,");
    expect(preview.textContent).toContain("nous ne pouvons pas donner suite");
    expect(preview.textContent).toContain("Motif :");
    expect(preview.textContent).toContain("Permis trop récent.");
  });

  it("says on the button when saving sends an e-mail", () => {
    const onSave = show();
    choose("REJECTED");
    write(/Motif du refus/, "Permis trop récent.");
    fireEvent.click(screen.getByRole("button", { name: "Enregistrer et envoyer l'e-mail" }));

    expect(onSave).toHaveBeenCalledWith({ status: "REJECTED", note: "", interviewAt: undefined, candidateMessage: "Permis trop récent." }, true);
  });

  it("does not announce an e-mail when only the internal note changes", () => {
    show({ status: "REJECTED", candidateMessage: "Permis trop récent.", emailStatus: "SENT" });
    write(/Note interne/, "Vu");

    expect(screen.getByRole("button", { name: "Enregistrer" })).toBeTruthy();
  });

  it("says that nothing will be e-mailed to a candidate without an address", () => {
    show({ email: null });
    choose("REJECTED");

    expect(screen.getByText(/Aucun e-mail ne sera envoyé/)).toBeTruthy();
    expect(screen.getByRole("button", { name: "Enregistrer" })).toBeTruthy();
  });

  it("asks for the reason before saving a refusal", () => {
    const onSave = show();
    choose("REJECTED");
    fireEvent.click(screen.getByRole("button", { name: "Enregistrer et envoyer l'e-mail" }));

    expect(screen.getByRole("alert").textContent).toContain("motif du refus");
    expect(onSave).not.toHaveBeenCalled();
  });
});

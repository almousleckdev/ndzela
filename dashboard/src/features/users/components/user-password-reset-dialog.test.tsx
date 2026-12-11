import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { UserPasswordResetDialog } from "@/features/users/components/user-password-reset-dialog";

const open = (onConfirm = vi.fn().mockResolvedValue(undefined)) => {
  render(<UserPasswordResetDialog userName="OBIANG Awa" onClose={() => {}} onConfirm={onConfirm} />);
  return onConfirm;
};
const field = (label: string) => screen.getByLabelText(label) as HTMLInputElement;

describe("UserPasswordResetDialog", () => {
  it("reminds the admin to tell the person and that it must be changed", () => {
    open();

    expect(screen.getByText(/Communiquez ce mot de passe à cette personne/)).toBeInTheDocument();
  });

  it("generates a password, fills both fields, and submits it", async () => {
    const onConfirm = open();

    await userEvent.click(screen.getByRole("button", { name: "Générer" }));
    const password = field("Mot de passe provisoire").value;
    expect(password).toHaveLength(12);
    expect(field("Confirmer le mot de passe").value).toBe(password);

    await userEvent.click(screen.getByRole("button", { name: "Enregistrer" }));

    await waitFor(() => expect(onConfirm).toHaveBeenCalledWith(password));
  });

  it("refuses two passwords that differ", async () => {
    const onConfirm = open();

    await userEvent.type(field("Mot de passe provisoire"), "Temp-Pass-2026");
    await userEvent.type(field("Confirmer le mot de passe"), "Temp-Pass-2027");
    await userEvent.click(screen.getByRole("button", { name: "Enregistrer" }));

    expect(await screen.findByText("Les mots de passe ne correspondent pas")).toBeInTheDocument();
    expect(onConfirm).not.toHaveBeenCalled();
  });
});

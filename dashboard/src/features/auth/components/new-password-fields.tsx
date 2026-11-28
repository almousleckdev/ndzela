import { KeyRound } from "lucide-react";
import type { UseFormRegisterReturn } from "react-hook-form";
import { FormField } from "@/components/ui/form-field";

interface NewPasswordFieldsProps {
  password: UseFormRegisterReturn;
  confirmation: UseFormRegisterReturn;
  passwordError?: string;
  confirmationError?: string;
}

export function NewPasswordFields({ password, confirmation, passwordError, confirmationError }: NewPasswordFieldsProps) {
  return (
    <>
      <FormField
        label="Nouveau mot de passe"
        icon={KeyRound}
        type="password"
        autoComplete="new-password"
        placeholder="••••••••"
        hint="8 caractères minimum, avec majuscule, minuscule, chiffre et caractère spécial."
        error={passwordError}
        {...password}
      />
      <FormField
        label="Confirmer le mot de passe"
        icon={KeyRound}
        type="password"
        autoComplete="new-password"
        placeholder="••••••••"
        error={confirmationError}
        {...confirmation}
      />
    </>
  );
}

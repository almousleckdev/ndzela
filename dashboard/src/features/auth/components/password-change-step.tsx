"use client";

import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { Button } from "@/components/ui/button";
import { NewPasswordFields } from "@/features/auth/components/new-password-fields";
import { StepHeader } from "@/features/auth/components/step-header";
import { resetPasswordSchema, type ResetPasswordValues } from "@/features/auth/schemas/auth";

interface PasswordChangeStepProps {
  onSubmit: (values: ResetPasswordValues) => void;
}

// A temporary password set by an administrator must be replaced before this sign-in can continue.
export function PasswordChangeStep({ onSubmit }: PasswordChangeStepProps) {
  const { register, handleSubmit, formState } = useForm<ResetPasswordValues>({ resolver: zodResolver(resetPasswordSchema) });
  return (
    <form onSubmit={handleSubmit(onSubmit)} className="space-y-5" noValidate>
      <StepHeader title="Choisissez un nouveau mot de passe" description="Un administrateur a défini un mot de passe provisoire pour votre compte. Choisissez-en un nouveau pour continuer." />
      <NewPasswordFields password={register("newPassword")} confirmation={register("confirmPassword")}
        passwordError={formState.errors.newPassword?.message} confirmationError={formState.errors.confirmPassword?.message} />
      <Button type="submit" size="xl" className="w-full" isLoading={formState.isSubmitting}>Continuer</Button>
    </form>
  );
}

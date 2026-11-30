"use client";

import { useState } from "react";
import { useToast } from "@/hooks/use-toast";
import { getErrorMessage } from "@/lib/errors";
import { emailToast } from "@/features/inquiries/lib/email-toast";
import { inquiriesService } from "@/features/inquiries/services/inquiries.service";

// Sends a candidate the decision again and says what happened
export function useResendDecision(onDone: () => void) {
  const { addToast } = useToast();
  const [sending, setSending] = useState<string | null>(null);
  const resend = async (id: string) => {
    setSending(id);
    try {
      addToast(emailToast((await inquiriesService.notifyCandidate(id)).emailStatus));
      onDone();
    } catch (failure) {
      addToast({ title: "Erreur", description: getErrorMessage(failure, "Impossible de renvoyer l'e-mail."), type: "error" });
    } finally {
      setSending(null);
    }
  };
  return { sending, resend };
}

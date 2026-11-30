import type { EmailStatus } from "@/features/inquiries/types";

// What staff are told after an e-mail was due
export function emailToast(status: EmailStatus): { title: string; description: string; type: "success" | "error" | "warning" } {
  if (status === "SENT") return { title: "E-mail envoyé", description: "Le service d'e-mail a accepté le message.", type: "success" };
  if (status === "FAILED") return { title: "E-mail non envoyé", description: "La personne n'a rien reçu. Réessayez avec « Renvoyer » ou contactez-la autrement.", type: "error" };
  return { title: "Enregistré sans e-mail", description: "Aucune adresse e-mail : prévenez la personne par WhatsApp ou par téléphone.", type: "warning" };
}

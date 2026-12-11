import { z } from "zod";
import { nationalNumberSchema } from "@/lib/phone";

export const userSchema = z.object({
  email: z.email("Adresse email invalide"),
  firstName: z.string().max(100, "Le prénom est trop long"),
  lastName: z.string().max(100, "Le nom est trop long"),
  phoneNumber: nationalNumberSchema,
});

export type UserValues = z.infer<typeof userSchema>;

export const temporaryPasswordSchema = z
  .object({
    password: z.string().min(8, "Le mot de passe doit contenir au moins 8 caractères").max(72, "72 caractères maximum"),
    confirmation: z.string(),
  })
  .refine((values) => values.password === values.confirmation, { path: ["confirmation"], message: "Les mots de passe ne correspondent pas" });
export type TemporaryPasswordValues = z.infer<typeof temporaryPasswordSchema>;

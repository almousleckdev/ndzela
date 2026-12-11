import { z } from "zod";

export const DEFAULT_DEPOSIT = "250000";

// A whole amount in FCFA, at least 1.
export const depositSchema = z
  .string()
  .trim()
  .regex(/^\d{1,14}$/, "Montant invalide (chiffres uniquement)")
  .refine((value) => Number(value) > 0, "La caution doit être supérieure à 0");

// Empty keeps the vehicle's own rent; set it to charge this contract a different one (it varies by
// country and over time, and setting it here never changes the vehicle's own rate).
export const contractDailyRentSchema = z
  .string()
  .trim()
  .refine((value) => value === "" || /^\d{1,14}$/.test(value), "Montant invalide (chiffres uniquement)")
  .refine((value) => value === "" || Number(value) > 0, "Le loyer doit être supérieur à 0");

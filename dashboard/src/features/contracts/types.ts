export interface ContractTerms {
  startDate: string;
  // Null for an open-ended contract (Mali car or moto): it is tacitly renewed day to day, with no fixed end.
  endDate: string | null;
  billableDays: number;
  dailyRent: number;
  deposit: number;
  // Null alongside endDate, for the same reason: there is no fixed total to compute.
  totalPrice: number | null;
}

export interface Contract extends ContractTerms {
  id: string;
  contractNumber: string;
  status: "ACTIVE" | "TERMINATED" | "COMPLETED";
  driverId: string;
  vehicleId: string;
  revision: number;
  updatedAt: string | null;
  createdAt: string;
  endedAt: string | null;
  endReason: string | null;
  // Set together, only after a rent correction (forward-only): the rent before the fix, and the first
  // day the new one applies. Null until the contract's rent is ever corrected.
  rentBeforeCorrection: number | null;
  rentCorrectedFrom: string | null;
}

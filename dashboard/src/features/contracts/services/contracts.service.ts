import { apiClient } from "@/lib/api/api-client";
import type { Contract, ContractTerms } from "@/features/contracts/types";

export const contractsService = {
  preview: (vehicleId: string, deposit: number, usedDays = 0, dailyRent: number | null = null, startDate: string | null = null) =>
    apiClient<ContractTerms>("/contracts/preview", { method: "POST", body: { vehicleId, deposit, usedDays, dailyRent, startDate } }),

  ofDriver: (driverId: string) => apiClient<Contract[]>(`/contracts?driverId=${driverId}`),

  ofVehicle: (vehicleId: string) => apiClient<Contract[]>(`/contracts?vehicleId=${vehicleId}`),

  get: (id: string) => apiClient<Contract>(`/contracts/${id}`),

  pdfPath: (id: string) => `/contracts/${id}/pdf`,
};

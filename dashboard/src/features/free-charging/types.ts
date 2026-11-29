export type AgreementStatus = "ACTIVE" | "SUSPENDED" | "REVOKED";

export type EligibilityReason =
  | "ELIGIBLE"
  | "NO_AGREEMENT"
  | "AGREEMENT_SUSPENDED"
  | "AGREEMENT_NOT_STARTED"
  | "AGREEMENT_ENDED"
  | "OUTSIDE_WINDOW"
  | "UNPAID_DAYS"
  | "RENT_TO_PAY"
  | "DRIVER_SUSPENDED"
  | "NO_ACTIVE_CONTRACT"
  | "NOT_LINKED";

export type Membership = "ALL" | "IN_PROGRAM" | "NOT_IN_PROGRAM";

export interface Agreement {
  id: string;
  driverId: string;
  driverName: string;
  startsOn: string;
  endsOn: string | null;
  status: AgreementStatus;
  conditions: string | null;
  eligibility: EligibilityReason;
  unpaidDays: number;
  lastFreeUse: string | null;
  freeUses?: number;
  phone?: string | null;
  email?: string | null;
  fleetNumber?: string | null;
  plate?: string | null;
}

export interface AgreementInput {
  startsOn: string;
  endsOn: string | null;
  conditions: string | null;
}

export interface FreeHistory {
  driverId: string;
  driverName: string;
  total: number;
  totalEnergyKwh: number;
  firstUsedAt: string | null;
  lastUsedAt: string | null;
  items: FreeChargingUse[];
}

export interface FreeChargingUse {
  sessionId: string;
  driverId: string;
  driverName: string;
  startedAt: string;
  energyKwh: number | null;
  stopReason: string | null;
}

export type Weekday = "MONDAY" | "TUESDAY" | "WEDNESDAY" | "THURSDAY" | "FRIDAY" | "SATURDAY" | "SUNDAY";

export interface FreeWindow {
  day: Weekday;
  from: string;
  until: string;
  endOfDay: boolean;
}

export interface FreeWindowInput {
  day: Weekday;
  from: string;
  until: string | null;
  endOfDay: boolean;
}

export interface DriverOption {
  driverId: string;
  customerId: string | null;
  fullName: string;
  phone: string | null;
  email: string | null;
  fleetNumber: string | null;
  plate: string | null;
  status: string;
  linked: boolean;
  inProgram: boolean;
  agreementId: string | null;
  agreementStatus: string | null;
}

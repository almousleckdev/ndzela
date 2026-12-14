export type ApplicationStatus = "NEW" | "CONTACTED" | "ACCEPTED" | "REJECTED";
export type MessageStatus = "NEW" | "HANDLED";
// SENT: the mail service accepted it. UNVERIFIED: sent before failures were reported.
export type EmailStatus = "NONE" | "SENT" | "FAILED" | "NO_EMAIL" | "UNVERIFIED";
export type ApplicationFileKind = "photo" | "licence" | "id" | "address-proof" | "seeg-receipt" | "cv";

// A driver application sent from the public website.
export interface Application {
  id: string;
  firstName: string;
  lastName: string;
  phone: string;
  email: string | null;
  birthDate: string | null;
  city: string | null;
  address: string | null;
  licenceNumber: string | null;
  message: string | null;
  hasAddressProof: boolean;
  hasSeegReceipt: boolean;
  hasCv: boolean;
  drivingExperienceYears: number | null;
  status: ApplicationStatus;
  staffNote: string | null;
  interviewAt: string | null;
  candidateMessage: string | null;
  // True when the decision e-mail was attempted and failed to send: the candidate was NOT notified.
  notificationFailed: boolean;
  emailStatus: EmailStatus;
  emailedAt: string | null;
  reviewedBy: string | null;
  reviewedAt: string | null;
  createdAt: string;
}

// A message sent from the contact page of the public website.
export interface ContactMessage {
  id: string;
  name: string;
  email: string | null;
  phone: string | null;
  subject: string;
  message: string;
  status: MessageStatus;
  handledBy: string | null;
  handledAt: string | null;
  replyMessage: string | null;
  repliedBy: string | null;
  repliedAt: string | null;
  replyFailed: boolean;
  createdAt: string;
  // Every e-mail reply, oldest first
  replies: Reply[];
}

export interface Reply {
  id: string;
  message: string;
  sentBy: string | null;
  sentAt: string;
  status: EmailStatus;
}

// The staff's follow-up
export interface ApplicationDecision {
  status: ApplicationStatus;
  note?: string;
  interviewAt?: string;
  candidateMessage?: string;
}

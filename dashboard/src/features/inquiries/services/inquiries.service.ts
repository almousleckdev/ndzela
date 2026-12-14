import { apiBlob, apiClient } from "@/lib/api/api-client";
import type { Page } from "@/lib/api/page";
import { queryString } from "@/lib/api/query";
import type { Application, ApplicationDecision, ApplicationFileKind, ApplicationStatus, ContactMessage, MessageStatus } from "@/features/inquiries/types";

export const inquiriesService = {
  applications: (status: ApplicationStatus, q: string, from: string | null, to: string | null, page: number, size: number) =>
    apiClient<Page<Application>>(`/applications?${queryString({ status, q: q.trim() || undefined, from: from || undefined, to: to || undefined, page, size })}`),
  application: (id: string) => apiClient<Application>(`/applications/${id}`),
  updateApplication: (id: string, decision: ApplicationDecision) => apiClient<Application>(`/applications/${id}/status`, { method: "POST", body: decision }),
  applicationCounts: () => apiClient<Record<ApplicationStatus, number>>("/applications/counts"),
  notifyCandidate: (id: string) => apiClient<Application>(`/applications/${id}/notify`, { method: "POST" }),
  deleteApplication: (id: string) => apiClient(`/applications/${id}`, { method: "DELETE" }),
  // The file as a blob
  applicationFile: (id: string, kind: ApplicationFileKind) => apiBlob(`/applications/${id}/files/${kind}`),
  messages: (status: MessageStatus | "", q: string, page: number, size: number) =>
    apiClient<Page<ContactMessage>>(`/contact-messages?${queryString({ status: status || undefined, q: q.trim() || undefined, page, size })}`),
  handleMessage: (id: string) => apiClient<ContactMessage>(`/contact-messages/${id}/handle`, { method: "POST" }),
  replyToMessage: (id: string, message: string) => apiClient<ContactMessage>(`/contact-messages/${id}/reply`, { method: "POST", body: { message } }),
  resendReply: (id: string, replyId: string) => apiClient<ContactMessage>(`/contact-messages/${id}/replies/${replyId}/resend`, { method: "POST" }),
  deleteMessage: (id: string) => apiClient(`/contact-messages/${id}`, { method: "DELETE" }),
  newCount: async () => (await apiClient<{ count: number }>("/inquiries/new-count")).count,
};

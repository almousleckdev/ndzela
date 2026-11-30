import { Badge } from "@/components/ui/badge";
import { EMAIL_STATUS_BADGE, EMAIL_STATUS_LABELS } from "@/features/inquiries/lib/labels";
import type { EmailStatus } from "@/features/inquiries/types";

export function EmailBadge({ status }: { status: Exclude<EmailStatus, "NONE"> }) {
  return <Badge variant={EMAIL_STATUS_BADGE[status]} className="whitespace-nowrap">{EMAIL_STATUS_LABELS[status]}</Badge>;
}

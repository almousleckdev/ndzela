import { Button } from "@/components/ui/button";
import { formatDateTime } from "@/lib/time";
import { EmailBadge } from "@/features/inquiries/components/email-badge";
import type { Reply } from "@/features/inquiries/types";

interface ReplyHistoryProps {
  replies: Reply[];
  sending: string | null;
  onResend?: (replyId: string) => void;
}

// Every e-mail reply, oldest first, with what happened to it
export function ReplyHistory({ replies, sending, onResend }: ReplyHistoryProps) {
  if (replies.length === 0) return null;
  return (
    <div>
      <p className="mb-2 text-sm font-medium">Réponses par e-mail ({replies.length})</p>
      <ol className="space-y-2">
        {replies.map((reply) => (
          <li key={reply.id} className={`rounded-lg border p-3 text-sm ${reply.status === "FAILED" ? "border-red-300 bg-red-50/50" : "border-slate-200"}`}>
            <div className="flex flex-wrap items-center justify-between gap-2">
              <p className="text-xs text-slate-500">{formatDateTime(reply.sentAt)}{reply.sentBy ? ` · ${reply.sentBy}` : ""}</p>
              {reply.status !== "NONE" && <EmailBadge status={reply.status} />}
            </div>
            <p className="mt-1 whitespace-pre-line break-words text-slate-700">{reply.message}</p>
            {reply.status === "FAILED" && <p className="mt-2 text-red-700">Le visiteur n&apos;a pas reçu cette réponse.</p>}
            {onResend && (reply.status === "FAILED" || reply.status === "UNVERIFIED") && (
              <Button size="sm" variant="outline" className="mt-2" isLoading={sending === reply.id} onClick={() => onResend(reply.id)}>Renvoyer</Button>
            )}
          </li>
        ))}
      </ol>
    </div>
  );
}

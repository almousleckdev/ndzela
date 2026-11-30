import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { None, Stack } from "@/components/data-table/cells";
import { columnsFor } from "@/components/data-table/features";
import { formatDateTime } from "@/lib/time";
import { whatsappLink } from "@/lib/whatsapp";
import { EmailBadge } from "@/features/inquiries/components/email-badge";
import { APPLICATION_STATUS_BADGE, APPLICATION_STATUS_LABELS } from "@/features/inquiries/lib/labels";
import type { Application } from "@/features/inquiries/types";

const col = columnsFor<Application>();

interface Actions {
  onOpen: (application: Application) => void;
  onResend?: (id: string) => void;
  sending: string | null;
}

function Decision({ row }: { row: Application }) {
  if (row.status === "ACCEPTED" && row.interviewAt) return <Stack primary="Entretien" secondary={formatDateTime(row.interviewAt)} />;
  if (row.status === "REJECTED" && row.candidateMessage) return <Stack primary="Motif" secondary={<span title={row.candidateMessage}>{row.candidateMessage}</span>} />;
  return <None />;
}

export function applicationColumns({ onOpen, onResend, sending }: Actions) {
  return col.columns([
    col.accessor("createdAt", { id: "createdAt", header: "Reçue le", enableSorting: false, cell: (c) => <span className="whitespace-nowrap tabular-nums">{formatDateTime(c.getValue())}</span> }),
    col.display({ id: "candidate", header: "Candidat", cell: (c) => <Stack primary={`${c.row.original.firstName} ${c.row.original.lastName}`} secondary={c.row.original.phone} /> }),
    col.accessor("city", { id: "city", header: "Ville", enableSorting: false, cell: (c) => c.getValue() ?? <None /> }),
    col.accessor("licenceNumber", { id: "licence", header: "Permis", enableSorting: false, cell: (c) => c.getValue() ?? <None /> }),
    col.accessor("status", { id: "status", header: "Suivi", enableSorting: false, cell: (c) => <Badge variant={APPLICATION_STATUS_BADGE[c.getValue()]}>{APPLICATION_STATUS_LABELS[c.getValue()]}</Badge> }),
    col.display({ id: "decision", header: "Décision", cell: (c) => <Decision row={c.row.original} /> }),
    col.display({ id: "email", header: "E-mail", cell: (c) => {
      const row = c.row.original;
      if (row.emailStatus === "NONE") return <None />;
      return (
        <div className="flex items-center gap-2">
          <EmailBadge status={row.emailStatus} />
          {row.emailStatus === "FAILED" && onResend && <Button size="sm" variant="outline" isLoading={sending === row.id} onClick={() => onResend(row.id)}>Renvoyer</Button>}
          {row.emailStatus === "NO_EMAIL" && <a href={whatsappLink(row.phone)} target="_blank" rel="noopener noreferrer" className="text-sm font-medium text-green-700 hover:underline">WhatsApp</a>}
        </div>
      );
    } }),
    col.display({ id: "actions", header: () => <span className="sr-only">Actions</span>, enableHiding: false, cell: (c) => <div className="flex justify-end"><Button variant="ghost" size="sm" onClick={() => onOpen(c.row.original)}>Ouvrir</Button></div> }),
  ]);
}

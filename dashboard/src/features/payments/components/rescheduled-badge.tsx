import { Badge } from "@/components/ui/badge";

export function RescheduledBadge({ days }: { days: number }) {
  return (
    <Badge variant="info" className="whitespace-nowrap" title="Jours de loyer reportés à la fin du contrat">
      Rééchelonné · {days} jour{days > 1 ? "s" : ""}
    </Badge>
  );
}

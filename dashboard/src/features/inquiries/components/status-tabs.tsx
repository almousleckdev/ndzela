import { Tabs } from "@/components/ui/tabs";
import type { ApplicationStatus } from "@/features/inquiries/types";

const GROUPS: { value: ApplicationStatus | "ALL"; label: string }[] = [
  { value: "ALL", label: "Toutes" },
  { value: "NEW", label: "Nouvelles" },
  { value: "CONTACTED", label: "Contactées" },
  { value: "ACCEPTED", label: "Acceptées" },
  { value: "REJECTED", label: "Refusées" },
];

interface StatusTabsProps {
  value: ApplicationStatus | "";
  counts: Record<ApplicationStatus, number> | null;
  onChange: (next: ApplicationStatus | "") => void;
}

export function StatusTabs({ value, counts, onChange }: StatusTabsProps) {
  const count = (group: ApplicationStatus | "ALL") => {
    if (!counts) return "";
    return ` (${group === "ALL" ? Object.values(counts).reduce((sum, n) => sum + n, 0) : counts[group]})`;
  };
  return (
    <div className="overflow-x-auto px-4">
      <Tabs label="Suivi des candidatures" value={value || "ALL"} onChange={(next) => onChange(next === "ALL" ? "" : next)}
        tabs={GROUPS.map((group) => ({ value: group.value, label: `${group.label}${count(group.value)}` }))} />
    </div>
  );
}

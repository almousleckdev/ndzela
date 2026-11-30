import { Select } from "@/components/ui/select";
import { SESSION_STATE_OPTIONS } from "@/features/charging/components/session-format";

export function SessionStateFilter({ value, onChange }: { value: string; onChange: (next: string) => void }) {
  return (
    <Select aria-label="État de la session" className="w-48" value={value} onChange={(event) => onChange(event.target.value)}>
      <option value="">Tous les états</option>
      {SESSION_STATE_OPTIONS.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
    </Select>
  );
}

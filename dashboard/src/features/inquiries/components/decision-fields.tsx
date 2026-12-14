import { Label } from "@/components/ui/label";
import { FIELD } from "@/features/inquiries/components/field-styles";

const COPY = {
  CONTACTED: { label: "Informations pour l'entretien (facultatif)", help: "Ajoutées à l'e-mail sous la date : adresse, personne à demander, documents à apporter.", placeholder: "Adresse : …\nÀ demander : …\nDocuments à apporter : permis original, pièce d'identité, …" },
  ACCEPTED: { label: "Message au candidat (facultatif)", help: "Ajouté à l'e-mail de bienvenue : prochaines étapes, date de prise de poste, documents à apporter.", placeholder: "Prochaine étape : signature du contrat le …" },
  REJECTED: { label: "Motif du refus (obligatoire)", help: "Le candidat lira ce motif tel quel dans l'e-mail.", placeholder: "Expliquez en une ou deux phrases pourquoi la candidature n'est pas retenue." },
};
const MAX = 500;

interface DecisionFieldsProps {
  status: "CONTACTED" | "ACCEPTED" | "REJECTED";
  interview: string;
  onInterview: (next: string) => void;
  message: string;
  onMessage: (next: string) => void;
}

export function DecisionFields({ status, interview, onInterview, message, onMessage }: DecisionFieldsProps) {
  const copy = COPY[status];
  return (
    <>
      {status === "CONTACTED" && (
        <div>
          <Label htmlFor="application-interview">Date et heure de l&apos;entretien (obligatoire)</Label>
          <input id="application-interview" type="datetime-local" value={interview} onChange={(event) => onInterview(event.target.value)} className={FIELD} />
        </div>
      )}
      <div>
        <Label htmlFor="application-answer">{copy.label}</Label>
        <p id="application-answer-help" className="mb-1.5 text-xs text-slate-500">{copy.help}</p>
        <textarea id="application-answer" aria-describedby="application-answer-help" rows={4} maxLength={MAX} placeholder={copy.placeholder} value={message} onChange={(event) => onMessage(event.target.value)} className={FIELD} />
        <p className="mt-1 text-right text-xs tabular-nums text-slate-400">{message.length}/{MAX}</p>
      </div>
    </>
  );
}

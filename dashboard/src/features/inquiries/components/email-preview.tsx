export function EmailPreview({ to, text }: { to: string; text: string }) {
  return (
    <section aria-label="Aperçu de l'e-mail" className="overflow-hidden rounded-lg border border-slate-200">
      <div className="border-b border-slate-200 bg-slate-50 px-3 py-2 text-xs text-slate-600">
        <p className="font-semibold text-slate-800">Aperçu de l&apos;e-mail</p>
        <p className="break-all">À : {to}</p>
      </div>
      <p className="whitespace-pre-line break-words px-3 py-3 text-sm text-slate-700">{text}</p>
    </section>
  );
}

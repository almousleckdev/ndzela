// 23000 becomes "23 000 FCFA".
export function formatFcfa(amount: number): string {
  // The French grouping space is a narrow no-break space that most fonts draw too tight
  return `${new Intl.NumberFormat("fr-FR").format(amount).replace(/\u202f/g, "\u00a0")}\u00a0FCFA`;
}

// An open-ended contract (Mali car or moto) has no fixed total: the server sends null for it, never 0 \u2014
// 0 would falsely say nothing more is owed. Shows the codebase's usual dash for an absent value.
export function formatFcfaOrDash(amount: number | null): string {
  return amount == null ? "-" : formatFcfa(amount);
}

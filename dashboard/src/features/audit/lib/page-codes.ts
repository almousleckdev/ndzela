export const AUDITED_PAGES: { code: string; prefix: string }[] = [
  { code: "PAYMENTS", prefix: "/finance/payments" },
  { code: "ARREARS", prefix: "/finance/arrears" },
  { code: "PAYMENTS_HISTORY", prefix: "/finance/history" },
  { code: "EARNINGS", prefix: "/finance/earnings" },
  { code: "CHARGING", prefix: "/charging" },
  { code: "FREE_CHARGING", prefix: "/free-charging" },
  { code: "DRIVERS", prefix: "/drivers" },
  { code: "VEHICLES", prefix: "/vehicles" },
  { code: "CONTRACTS", prefix: "/contracts" },
  { code: "INQUIRIES", prefix: "/inquiries" },
  { code: "USERS", prefix: "/users" },
  { code: "ROLES", prefix: "/roles" },
  { code: "AUDIT", prefix: "/audit" },
  { code: "NOTIFICATIONS", prefix: "/notifications" },
  { code: "PROFILE", prefix: "/profile" },
  { code: "SETTINGS", prefix: "/settings" },
];

export function resolvePageCode(pathname: string): string | null {
  if (pathname === "/") return "DASHBOARD";
  const matches = AUDITED_PAGES.filter((p) => pathname.startsWith(p.prefix));
  if (matches.length === 0) return null;
  return matches.reduce((longest, p) => (p.prefix.length > longest.prefix.length ? p : longest)).code;
}

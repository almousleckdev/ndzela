import { describe, expect, it } from "vitest";
import { resolvePageCode } from "@/features/audit/lib/page-codes";

describe("resolvePageCode", () => {
  it("maps the dashboard root", () => { expect(resolvePageCode("/")).toBe("DASHBOARD"); });
  it("maps a top-level page", () => { expect(resolvePageCode("/drivers")).toBe("DRIVERS"); });
  it("maps a detail route to its parent page", () => {
    expect(resolvePageCode("/drivers/42")).toBe("DRIVERS");
    expect(resolvePageCode("/drivers/42/edit")).toBe("DRIVERS");
  });
  it("tells apart sibling finance pages", () => {
    expect(resolvePageCode("/finance/history")).toBe("PAYMENTS_HISTORY");
    expect(resolvePageCode("/finance/history/42")).toBe("PAYMENTS_HISTORY");
    expect(resolvePageCode("/finance/payments")).toBe("PAYMENTS");
  });
  it("returns null for a route outside the known pages", () => {
    expect(resolvePageCode("/login")).toBeNull();
    expect(resolvePageCode("/unknown")).toBeNull();
  });
});

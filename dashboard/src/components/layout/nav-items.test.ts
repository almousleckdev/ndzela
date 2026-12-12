import { describe, expect, it } from "vitest";
import { firstAccessibleHref } from "@/components/layout/nav-items";
import { PERMISSIONS, type Permission } from "@/features/access/lib/permissions";

describe("firstAccessibleHref", () => {
  it("returns the first nav item, in order, that the role has permission for", () => {
    const can = (p: Permission) => p === PERMISSIONS.PAYMENTS_READ || p === PERMISSIONS.VEHICLES_READ;
    expect(firstAccessibleHref(can)).toBe("/finance/payments");
  });

  it("never returns the dashboard overview itself", () => {
    const can = (p: Permission) => p === PERMISSIONS.DASHBOARD_READ;
    expect(firstAccessibleHref(can)).toBeNull();
  });

  it("returns null when the role has none of the nav permissions", () => {
    expect(firstAccessibleHref(() => false)).toBeNull();
  });
});

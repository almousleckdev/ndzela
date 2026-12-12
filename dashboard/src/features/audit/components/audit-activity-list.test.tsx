import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { AuditActivityList } from "@/features/audit/components/audit-activity-list";
import { groupAuditLog } from "@/features/audit/lib/audit-grouping";
import type { AuditLog } from "@/features/audit/types";
import type { Country } from "@/features/auth/types";

const GABON: Country = { id: "c1", code: "GA", name: "Gabon", currencyCode: "XAF", phoneCode: "+241", timezone: "Africa/Libreville", defaultLanguage: "fr" };

function log(overrides: Partial<AuditLog> = {}): AuditLog {
  return {
    id: overrides.id ?? "id1", createdAt: "2026-12-11T10:00:00Z", actor: "awa@ndzela.test", action: "PAGE_VIEWED",
    targetType: "PAGE", targetId: null, target: "Chauffeurs", result: "SUCCESS", reason: null, details: null,
    country: GABON, ipAddress: "10.0.0.1", requestId: "r1", actorType: "STAFF", ...overrides,
  };
}

describe("AuditActivityList", () => {
  it("expands a collapsed run of page views to show each one, and opens the detail dialog on click", () => {
    const a = log({ id: "a", target: "Chauffeurs" });
    const b = log({ id: "b", target: "Véhicules" });
    const groups = groupAuditLog([a, b], new Date("2026-12-11T18:00:00Z"));
    render(<AuditActivityList groups={groups} isGlobal={false} />);

    expect(screen.getByText(/2 pages consultées/)).toBeInTheDocument();
    expect(screen.queryByText("Véhicules")).not.toBeInTheDocument();

    fireEvent.click(screen.getByText(/2 pages consultées/));
    expect(screen.getByText("Véhicules")).toBeInTheDocument();

    fireEvent.click(screen.getByText("Véhicules"));
    expect(screen.getByRole("dialog")).toBeInTheDocument();
  });

  it("opens the detail dialog when an ordinary row is clicked", () => {
    const write = log({ id: "w", action: "DRIVER_UPDATED", target: "Jean" });
    const groups = groupAuditLog([write], new Date("2026-12-11T18:00:00Z"));
    render(<AuditActivityList groups={groups} isGlobal={false} />);

    fireEvent.click(screen.getByText("Jean"));

    expect(screen.getByRole("dialog")).toBeInTheDocument();
  });
});

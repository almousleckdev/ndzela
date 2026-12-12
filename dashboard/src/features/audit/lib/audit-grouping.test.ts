import { describe, expect, it } from "vitest";
import { groupAuditLog } from "@/features/audit/lib/audit-grouping";
import type { AuditLog } from "@/features/audit/types";
import type { Country } from "@/features/auth/types";

const GABON: Country = { id: "c1", code: "GA", name: "Gabon", currencyCode: "XAF", phoneCode: "+241", timezone: "Africa/Libreville", defaultLanguage: "fr" };
const MALI: Country = { id: "c2", code: "ML", name: "Mali", currencyCode: "XOF", phoneCode: "+223", timezone: "Africa/Bamako", defaultLanguage: "fr" };
const TODAY = new Date("2026-12-11T18:00:00Z");

let nextId = 0;
function log(overrides: Partial<AuditLog> = {}): AuditLog {
  nextId += 1;
  return {
    id: `id-${nextId}`, createdAt: "2026-12-11T10:00:00Z", actor: "awa@ndzela.test", action: "PAGE_VIEWED",
    targetType: "PAGE", targetId: null, target: "Chauffeurs", result: "SUCCESS", reason: null, details: null,
    country: GABON, ipAddress: "10.0.0.1", requestId: "r1", actorType: "STAFF", ...overrides,
  };
}

describe("groupAuditLog", () => {
  it("labels today, yesterday, and older days differently", () => {
    const groups = groupAuditLog([
      log({ createdAt: "2026-12-11T10:00:00Z" }),
      log({ createdAt: "2026-12-10T10:00:00Z" }),
      log({ createdAt: "2026-12-05T10:00:00Z" }),
    ], TODAY);
    expect(groups.map((g) => g.label)).toEqual(["Aujourd'hui", "Hier", "samedi 5 décembre 2026"]);
  });

  it("keeps a single page view as an ordinary row", () => {
    const only = log();
    const groups = groupAuditLog([only], TODAY);
    expect(groups[0].entries).toEqual([{ kind: "single", log: only }]);
  });

  it("collapses consecutive page views by the same actor and country", () => {
    const a = log({ id: "a" }); const b = log({ id: "b" }); const c = log({ id: "c" });
    const groups = groupAuditLog([a, b, c], TODAY);
    expect(groups[0].entries).toEqual([{ kind: "views", actor: "awa@ndzela.test", country: GABON, logs: [a, b, c] }]);
  });

  it("does not merge page views from different actors", () => {
    const a = log({ id: "a", actor: "awa@ndzela.test" });
    const b = log({ id: "b", actor: "jean@ndzela.test" });
    expect(groupAuditLog([a, b], TODAY)[0].entries).toEqual([{ kind: "single", log: a }, { kind: "single", log: b }]);
  });

  it("does not merge the same actor's page views across two different countries", () => {
    const a = log({ id: "a", country: GABON });
    const b = log({ id: "b", country: MALI });
    expect(groupAuditLog([a, b], TODAY)[0].entries).toEqual([{ kind: "single", log: a }, { kind: "single", log: b }]);
  });

  it("never merges two write actions, even from the same actor back to back", () => {
    const a = log({ id: "a", action: "DRIVER_UPDATED" });
    const b = log({ id: "b", action: "DRIVER_UPDATED" });
    expect(groupAuditLog([a, b], TODAY)[0].entries).toEqual([{ kind: "single", log: a }, { kind: "single", log: b }]);
  });

  it("a write action between two page views breaks the run", () => {
    const a = log({ id: "a" });
    const b = log({ id: "b", action: "DRIVER_UPDATED" });
    const c = log({ id: "c" });
    expect(groupAuditLog([a, b, c], TODAY)[0].entries).toEqual([{ kind: "single", log: a }, { kind: "single", log: b }, { kind: "single", log: c }]);
  });
});

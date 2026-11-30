import { expect, test } from "@playwright/test";
import { open, page0, signedIn } from "./support/fixtures";
import { MockApi } from "./support/mock-api";

const STAFF = ["inquiries:read", "inquiries:manage"];
const base = { phone: "+241 62 00 00 00", birthDate: "1986-04-02", city: "Libreville", address: "Okala", licenceNumber: "L-123", message: null, hasAddressProof: false, hasSeegReceipt: true,
  drivingExperienceYears: 8, staffNote: null, interviewAt: null, candidateMessage: null, notificationFailed: false, emailedAt: null, reviewedBy: null, reviewedAt: null, createdAt: "2026-11-20T09:00:00Z" };
const APPLICATIONS = [
  { ...base, id: "a1", firstName: "Jean", lastName: "Mba", email: "jean@example.com", status: "ACCEPTED", interviewAt: "2026-12-03T09:00:00Z", emailStatus: "SENT", emailedAt: "2026-11-21T09:00:00Z" },
  { ...base, id: "a2", firstName: "Paul", lastName: "Obiang", email: "paul@example.com", status: "REJECTED", candidateMessage: "Permis trop récent.", emailStatus: "FAILED", notificationFailed: true },
  { ...base, id: "a3", firstName: "Marc", lastName: "Essono", email: null, status: "ACCEPTED", interviewAt: "2026-12-04T08:00:00Z", emailStatus: "NO_EMAIL" },
  { ...base, id: "a4", firstName: "Luc", lastName: "Nze", email: "luc@example.com", status: "NEW", emailStatus: "NONE" },
];

function inbox() {
  return signedIn(new MockApi(), STAFF)
    .on("GET /applications", page0(APPLICATIONS))
    .on("GET /applications/counts", { NEW: 1, CONTACTED: 0, ACCEPTED: 2, REJECTED: 1 })
    .on("GET /inquiries/new-count", { count: 1 });
}

test.describe("driver applications", () => {
  test("shows each follow-up apart and sends a failed e-mail again", async ({ page }) => {
    const api = inbox().on("POST /applications/a2/notify", { ...APPLICATIONS[1], emailStatus: "SENT" });
    await open(page, api, "/inquiries");

    await expect(page.getByRole("tab", { name: "Toutes (4)" })).toBeVisible();
    await expect(page.getByRole("tab", { name: "Acceptées (2)" })).toBeVisible();
    await expect(page.getByText("Échec d'envoi")).toBeVisible();
    await page.getByRole("button", { name: "Renvoyer" }).click();
    await expect(page.getByText("E-mail envoyé", { exact: true }).first()).toBeVisible();
    expect(api.requestsTo("POST /applications/a2/notify")).toHaveLength(1);

    await page.getByRole("tab", { name: "Refusées (1)" }).click();
    await expect.poll(() => api.requestsTo("GET /applications").at(-1)?.query.get("status")).toBe("REJECTED");
  });

  test("previews the e-mail before an acceptance is sent", async ({ page }) => {
    const api = inbox().on("POST /applications/a4/status", { ...APPLICATIONS[3], status: "ACCEPTED", emailStatus: "SENT" });
    await open(page, api, "/inquiries");
    await page.getByRole("row", { name: /Luc Nze/ }).getByRole("button", { name: "Ouvrir" }).click();

    await page.getByLabel("Suivi", { exact: true }).selectOption("ACCEPTED");
    await page.getByLabel("Date et heure de l'entretien (obligatoire)").fill("2027-01-12T10:30");
    await page.getByLabel("Informations pour l'entretien (facultatif)").fill("Bureau d'Okala.\nApportez votre permis original.");
    await expect(page.getByRole("region", { name: "Aperçu de l'e-mail" })).toContainText("Apportez votre permis original.");
    await page.getByRole("button", { name: "Enregistrer et envoyer l'e-mail" }).click();

    await expect.poll(() => api.requestsTo("POST /applications/a4/status").length).toBe(1);
  });
});

import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { AgreementStats } from "@/features/free-charging/components/agreement-stats";
import type { Agreement } from "@/features/free-charging/types";

const agreement = (id: string, eligibility: Agreement["eligibility"]) => ({ id, status: "ACTIVE", eligibility }) as Agreement;

describe("AgreementStats", () => {
  it("counts a driver who still has yesterday's rent to pay as to regularise", () => {
    render(<AgreementStats items={[agreement("a", "UNPAID_DAYS"), agreement("b", "RENT_TO_PAY"), agreement("c", "OUTSIDE_WINDOW")]} />);

    expect(screen.getByText("À régulariser").parentElement).toHaveTextContent("2");
  });
});

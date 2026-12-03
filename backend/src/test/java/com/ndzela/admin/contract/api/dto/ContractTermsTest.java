package com.ndzela.admin.contract.api.dto;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ContractTermsTest {

    @Test
    void openEndedTermsHaveNoEndDateNoBillableDaysAndNoTotalPrice() {
        ContractTerms terms = ContractTerms.openEnded(LocalDate.of(2026, 1, 1), new BigDecimal("20000"), BigDecimal.ZERO);
        assertNull(terms.endDate());
        assertEquals(0, terms.billableDays());
        assertEquals(BigDecimal.ZERO, terms.deposit());
        assertNull(terms.totalPrice());
    }

    @Test
    void openEndedTermsKeepTheServerFixedDepositVerbatim() {
        ContractTerms terms = ContractTerms.openEnded(LocalDate.of(2026, 1, 1), new BigDecimal("3950"), new BigDecimal(23700));
        assertEquals(new BigDecimal(23700), terms.deposit());
    }
}

package com.ndzela.admin.common.export;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ExportAuditDetailTest {
    @Test
    void describeJoinsFormatCountAndTheFiltersThatApply() {
        assertEquals("Excel · 42 lignes · statut : Actif",
                ExportAuditDetail.describe(ExportFormat.XLSX, 42, "statut : Actif", null, ""));
    }

    @Test
    void describeWithNoFiltersIsJustFormatAndCount() {
        assertEquals("PDF · 3 lignes", ExportAuditDetail.describe(ExportFormat.PDF, 3));
    }

    @Test
    void dateRangeWithBothBoundsReadsAsARange() {
        assertEquals("du 01/01/2026 au 31/01/2026", ExportAuditDetail.dateRange(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31)));
    }

    @Test
    void dateRangeWithOnlyAStartReadsAsFromThatDay() {
        assertEquals("à partir du 01/01/2026", ExportAuditDetail.dateRange(LocalDate.of(2026, 1, 1), null));
    }

    @Test
    void dateRangeWithOnlyAnEndReadsAsUntilThatDay() {
        assertEquals("jusqu'au 31/01/2026", ExportAuditDetail.dateRange(null, LocalDate.of(2026, 1, 31)));
    }

    @Test
    void dateRangeWithNeitherBoundIsNull() {
        assertNull(ExportAuditDetail.dateRange(null, null));
    }
}

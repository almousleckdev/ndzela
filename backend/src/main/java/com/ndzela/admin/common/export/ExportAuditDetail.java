package com.ndzela.admin.common.export;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

// Builds an export's audit "details" text: format, row count, and whichever filters applied.
public final class ExportAuditDetail {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private ExportAuditDetail() {}

    public static String describe(ExportFormat format, int rowCount, String... filters) {
        StringBuilder detail = new StringBuilder(format == ExportFormat.XLSX ? "Excel" : "PDF")
                .append(" · ").append(rowCount).append(" lignes");
        for (String filter : filters) {
            if (filter != null && !filter.isBlank()) {
                detail.append(" · ").append(filter);
            }
        }
        return detail.toString();
    }

    public static String dateRange(LocalDate from, LocalDate to) {
        if (from == null && to == null) return null;
        if (from != null && to != null) return "du " + DATE.format(from) + " au " + DATE.format(to);
        return from != null ? "à partir du " + DATE.format(from) : "jusqu'au " + DATE.format(to);
    }
}

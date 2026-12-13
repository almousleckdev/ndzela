package com.ndzela.admin.common.export;

import java.util.List;

// A table ready to be written as a spreadsheet or a PDF. Cells are String, Number (numbers stay numbers in Excel), LocalDate or null.
// rowStatus, when given, is one tag per row that colors that row instead of the usual alternating band; null (every export
// but a driver's day-by-day calendar) keeps the plain banded look.
public record ExportTable(String title, ExportHeader header, List<ExportColumn> columns, List<List<Object>> rows, List<Object> totals, List<RowStatus> rowStatus) {
    public ExportTable(String title, ExportHeader header, List<ExportColumn> columns, List<List<Object>> rows, List<Object> totals) {
        this(title, header, columns, rows, totals, null);
    }

    /** "Période : ... · Exporté le ... · 12 lignes" */
    public String info() {
        int count = rows.size();
        return "Période : " + header.period() + " · Exporté le " + header.exportedAt() + " · " + count + (count > 1 ? " lignes" : " ligne");
    }

    /** How many columns the label of the totals row covers: from the first one up to the first filled cell after it. */
    public int totalsLabelSpan() {
        if (totals == null || !(totals.get(0) instanceof String)) {
            return 1;
        }
        int span = 1;
        while (span < totals.size() && totals.get(span) == null) {
            span++;
        }
        return span;
    }
}

package com.ndzela.admin.common.export;

import java.util.List;

// What sits on top of every export: the brand's name and logo (null: none), the dates the table covers, when it was exported,
// and optional extra lines of its own (a single driver's name, e-mail, vehicle...) shown above the dates, one per line.
public record ExportHeader(String brand, byte[] logo, String period, String exportedAt, List<String> detail) {
    public ExportHeader(String brand, byte[] logo, String period, String exportedAt) {
        this(brand, logo, period, exportedAt, List.of());
    }
}

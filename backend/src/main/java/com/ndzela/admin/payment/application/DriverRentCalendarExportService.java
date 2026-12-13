package com.ndzela.admin.payment.application;

import com.ndzela.admin.audit.application.AuditService;
import com.ndzela.admin.common.export.ExportAuditDetail;
import com.ndzela.admin.common.export.ExportColumn;
import com.ndzela.admin.common.export.ExportFile;
import com.ndzela.admin.common.export.ExportFormat;
import com.ndzela.admin.common.export.ExportKind;
import com.ndzela.admin.common.export.ExportTable;
import com.ndzela.admin.common.export.RowStatus;
import com.ndzela.admin.contract.api.dto.ContractResponse;
import com.ndzela.admin.contract.application.ContractService;
import com.ndzela.admin.country.application.ExportBranding;
import com.ndzela.admin.driver.application.DriverArrearsService;
import com.ndzela.admin.driver.application.model.DriverRef;
import com.ndzela.admin.payment.api.dto.AccountDayView;
import com.ndzela.admin.payment.api.dto.CancelledDayResponse;
import com.ndzela.admin.payment.api.dto.IncidentResponse;
import com.ndzela.admin.payment.api.dto.RescheduledDayResponse;
import com.ndzela.admin.payment.domain.DayIncidentKind;
import com.ndzela.admin.payment.domain.DayStatus;
import com.ndzela.admin.vehicle.application.VehicleService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

// A single driver's whole rent calendar, day by day: paid on time, paid late, unpaid, half-day, a stop,
// rescheduled or cancelled, each its own color, for /finance/history/{id}'s export (ADR-0020's framework).
@Service
@RequiredArgsConstructor
public class DriverRentCalendarExportService {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Map<DayStatus, RowStatus> PAID_ROW_STATUS = Map.of(DayStatus.PAID_ON_TIME, RowStatus.PAID, DayStatus.PAID_LATE, RowStatus.LATE, DayStatus.UNPAID, RowStatus.UNPAID);
    private static final Map<DayStatus, String> PAID_LABEL = Map.of(DayStatus.PAID_ON_TIME, "Payé à temps", DayStatus.PAID_LATE, "Payé en retard", DayStatus.UNPAID, "Impayé");
    private static final List<ExportColumn> COLUMNS = List.of(ExportColumn.of("Jour", ExportKind.DATE, 12), ExportColumn.text("Statut", 20),
            ExportColumn.of("Montant (FCFA)", ExportKind.MONEY, 14), ExportColumn.text("Payé le", 16), ExportColumn.text("Remarque", 34));

    private final AccountQueryService accounts;
    private final DriverArrearsService driverArrears;
    private final ContractService contracts;
    private final VehicleService vehicles;
    private final DayIncidentService incidents;
    private final RescheduledDaysService rescheduledDays;
    private final CancelledDaysService cancelledDays;
    private final ExportBranding branding;
    private final AuditService audit;

    @Transactional
    public ExportFile export(UUID driverId, ExportFormat format) {
        DriverRef driver = driverArrears.get(driverId);
        var account = accounts.account(driverId);
        ContractResponse contract = contracts.ofDriver(driverId).stream().findFirst().orElse(null);

        Map<LocalDate, IncidentResponse> incidentOf = incidents.list(driverId).stream().filter(i -> i.cancelledAt() == null)
                .collect(Collectors.toMap(IncidentResponse::day, i -> i, (a, b) -> a));
        Map<LocalDate, LocalDate> originalDayOf = rescheduledDays.list(driverId).stream()
                .collect(Collectors.toMap(RescheduledDayResponse::newDay, RescheduledDayResponse::originalDay, (a, b) -> a));

        List<Row> rows = new ArrayList<>();
        for (AccountDayView day : account.days()) {
            rows.add(rowOf(day, incidentOf.get(day.day()), originalDayOf.get(day.day())));
        }
        for (CancelledDayResponse cancelled : cancelledDays.list(driverId)) {
            rows.add(cancelledRow(cancelled));
        }
        rows.sort(Comparator.comparing(Row::day));

        List<List<Object>> lines = rows.stream().map(Row::cells).toList();
        List<RowStatus> rowStatus = rows.stream().map(Row::status).toList();
        audit.record("PAYMENTS_EXPORTED", "DRIVER", driverId.toString(), driver.fullName(), driver.countryId(),
                ExportAuditDetail.describe(format, lines.size(), "calendrier de " + driver.fullName()));
        var header = branding.header(null, null, driverDetail(driver, contract));
        ExportTable table = new ExportTable("Historique des paiements", header, COLUMNS, lines, null, rowStatus);
        return ExportFile.of(table, format, "historique-paiements");
    }

    private List<String> driverDetail(DriverRef driver, ContractResponse contract) {
        List<String> lines = new ArrayList<>();
        StringBuilder first = new StringBuilder("Chauffeur : ").append(driver.fullName());
        if (driver.email() != null && !driver.email().isBlank()) {
            first.append("  ·  ").append(driver.email());
        }
        lines.add(first.toString());
        if (contract != null) {
            StringBuilder second = new StringBuilder();
            if (contract.vehicleId() != null) {
                var vehicle = vehicles.get(contract.vehicleId());
                second.append("Véhicule : ").append(vehicle.fleetNumber()).append(" (").append(vehicle.plate()).append(')');
            }
            if (contract.startDate() != null) {
                if (!second.isEmpty()) {
                    second.append("  ·  ");
                }
                second.append("Contrat depuis le ").append(DATE.format(contract.startDate()));
            }
            if (!second.isEmpty()) {
                lines.add(second.toString());
            }
        }
        return lines;
    }

    private Row rowOf(AccountDayView day, IncidentResponse incident, LocalDate originalDay) {
        String paidLabel = PAID_LABEL.get(day.status());
        String settledAt = day.settledAt() == null ? "" : branding.dateTime(OffsetDateTime.ofInstant(day.settledAt(), ZoneOffset.UTC));
        Object amount = day.amount().setScale(0, RoundingMode.HALF_UP);
        if (incident != null && incident.kind() == DayIncidentKind.STOP) {
            return new Row(day.day(), RowStatus.STOP, List.of(day.day(), "Arrêt (loyer annulé)", amount, settledAt, note(incident)));
        }
        if (incident != null && incident.kind() == DayIncidentKind.HALF_DAY) {
            return new Row(day.day(), RowStatus.HALF, List.of(day.day(), "Demi-journée · " + paidLabel, amount, settledAt, note(incident)));
        }
        String remark = originalDay == null ? "" : "Rééchelonné (initialement prévu le " + DATE.format(originalDay) + ")";
        return new Row(day.day(), PAID_ROW_STATUS.get(day.status()), List.of(day.day(), paidLabel, amount, settledAt, remark));
    }

    private Row cancelledRow(CancelledDayResponse cancelled) {
        return new Row(cancelled.day(), RowStatus.CANCELLED, List.of(cancelled.day(), "Annulé", 0, "", cancelled.reason() == null ? "" : cancelled.reason()));
    }

    private static String note(IncidentResponse incident) {
        return incident.note() == null ? "" : incident.note();
    }

    private record Row(LocalDate day, RowStatus status, List<Object> cells) {}
}

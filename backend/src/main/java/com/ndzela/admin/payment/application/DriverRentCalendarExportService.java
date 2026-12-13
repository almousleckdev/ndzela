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
import com.ndzela.admin.payment.domain.IncidentCause;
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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

// A single driver's whole rent calendar, day by day: paid on time, paid late, unpaid, half-day, a stop,
// rescheduled or cancelled, each its own color, for /finance/history/{id}'s export (ADR-0020's framework).
// A stop waives the day's rent entirely (AccountCalculator never charges it), so it never reaches
// AccountQueryService.account(...).days() like a half-day does: it is added here as its own row, same as a cancelled day.
@Service
@RequiredArgsConstructor
public class DriverRentCalendarExportService {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Map<DayStatus, RowStatus> PAID_ROW_STATUS = Map.of(DayStatus.PAID_ON_TIME, RowStatus.PAID, DayStatus.PAID_LATE, RowStatus.LATE, DayStatus.UNPAID, RowStatus.UNPAID);
    private static final Map<DayStatus, String> PAID_LABEL = Map.of(DayStatus.PAID_ON_TIME, "Payé à temps", DayStatus.PAID_LATE, "Payé en retard", DayStatus.UNPAID, "Impayé");
    private static final Map<IncidentCause, String> CAUSE_LABEL = Map.of(IncidentCause.ELECTRICITY, "Coupure d'électricité", IncidentCause.LATE_SIGNING, "Contrat signé après 12 h",
            IncidentCause.OTHER, "Autre");
    private static final List<ExportColumn> COLUMNS = List.of(ExportColumn.of("Jour", ExportKind.DATE, 12), ExportColumn.text("Type de jour", 16), ExportColumn.text("Statut", 16),
            ExportColumn.of("Montant (FCFA)", ExportKind.MONEY, 14), ExportColumn.text("Payé le", 16), ExportColumn.text("Motif", 30), ExportColumn.text("Déclaré par", 20));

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
    public ExportFile export(UUID driverId, LocalDate from, LocalDate to, ExportFormat format) {
        DriverRef driver = driverArrears.get(driverId);
        var account = accounts.account(driverId);
        ContractResponse contract = contracts.ofDriver(driverId).stream().findFirst().orElse(null);

        Map<LocalDate, IncidentResponse> incidentOf = incidents.list(driverId).stream().filter(i -> i.cancelledAt() == null)
                .collect(Collectors.toMap(IncidentResponse::day, i -> i, (a, b) -> a));
        Map<LocalDate, RescheduledDayResponse> rescheduledOf = rescheduledDays.list(driverId).stream()
                .collect(Collectors.toMap(RescheduledDayResponse::newDay, r -> r, (a, b) -> a));

        List<Row> rows = new ArrayList<>();
        Set<LocalDate> covered = new HashSet<>();
        for (AccountDayView day : account.days()) {
            covered.add(day.day());
            rows.add(rowOf(day, incidentOf.get(day.day()), rescheduledOf.get(day.day())));
        }
        for (IncidentResponse incident : incidentOf.values()) {
            if (incident.kind() == DayIncidentKind.STOP && !covered.contains(incident.day())) {
                rows.add(stopRow(incident));
            }
        }
        for (CancelledDayResponse cancelled : cancelledDays.list(driverId)) {
            rows.add(cancelledRow(cancelled));
        }
        rows = rows.stream().filter(r -> inRange(r.day(), from, to)).sorted(Comparator.comparing(Row::day)).toList();

        List<List<Object>> lines = rows.stream().map(Row::cells).toList();
        List<RowStatus> rowStatus = rows.stream().map(Row::status).toList();
        audit.record("PAYMENTS_EXPORTED", "DRIVER", driverId.toString(), driver.fullName(), driver.countryId(),
                ExportAuditDetail.describe(format, lines.size(), "calendrier de " + driver.fullName()));
        var header = branding.header(from, to, driverDetail(driver, contract));
        ExportTable table = new ExportTable("Historique des paiements", header, COLUMNS, lines, null, rowStatus);
        return ExportFile.of(table, format, "historique-paiements");
    }

    private static boolean inRange(LocalDate day, LocalDate from, LocalDate to) {
        return (from == null || !day.isBefore(from)) && (to == null || !day.isAfter(to));
    }

    private List<String> driverDetail(DriverRef driver, ContractResponse contract) {
        List<String> lines = new ArrayList<>();
        StringBuilder first = new StringBuilder("Chauffeur : ").append(driver.fullName());
        if (driver.phone() != null && !driver.phone().isBlank()) {
            first.append("  ·  ").append(driver.phone());
        }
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
            if (contract.contractNumber() != null) {
                if (!second.isEmpty()) {
                    second.append("  ·  ");
                }
                second.append("Contrat N°").append(contract.contractNumber());
            }
            if (!second.isEmpty()) {
                lines.add(second.toString());
            }
            StringBuilder third = new StringBuilder();
            if (contract.startDate() != null) {
                third.append("Depuis le ").append(DATE.format(contract.startDate()));
            }
            if (contract.dailyRent() != null) {
                if (!third.isEmpty()) {
                    third.append("  ·  ");
                }
                third.append("Loyer journalier : ").append(contract.dailyRent()).append(" FCFA");
            }
            if (!third.isEmpty()) {
                lines.add(third.toString());
            }
        }
        return lines;
    }

    private Row rowOf(AccountDayView day, IncidentResponse incident, RescheduledDayResponse rescheduled) {
        String paidLabel = PAID_LABEL.get(day.status());
        String paidAt = day.settledAt() == null ? "" : branding.dateTime(OffsetDateTime.ofInstant(day.settledAt(), ZoneOffset.UTC));
        Object amount = day.amount().setScale(0, RoundingMode.HALF_UP);
        if (incident != null && incident.kind() == DayIncidentKind.HALF_DAY) {
            return new Row(day.day(), RowStatus.HALF, List.of(day.day(), "Demi-journée", paidLabel, amount, paidAt, motiveOf(incident), nameOf(incident.createdBy())));
        }
        if (rescheduled != null) {
            String motive = "Initialement prévu le " + DATE.format(rescheduled.originalDay()) + (blank(rescheduled.reason()) ? "" : " · " + rescheduled.reason());
            return new Row(day.day(), RowStatus.RESCHEDULED, List.of(day.day(), "Reprogrammé", paidLabel, amount, paidAt, motive, nameOf(rescheduled.rescheduledBy())));
        }
        return new Row(day.day(), PAID_ROW_STATUS.get(day.status()), List.of(day.day(), "Normal", paidLabel, amount, paidAt, "", ""));
    }

    private Row stopRow(IncidentResponse incident) {
        return new Row(incident.day(), RowStatus.STOP, List.of(incident.day(), "Arrêt", "Loyer annulé", 0, "", motiveOf(incident), nameOf(incident.createdBy())));
    }

    private Row cancelledRow(CancelledDayResponse cancelled) {
        return new Row(cancelled.day(), RowStatus.CANCELLED, List.of(cancelled.day(), "Annulé", "Loyer annulé", 0, "", blank(cancelled.reason()) ? "" : cancelled.reason(),
                nameOf(cancelled.cancelledBy())));
    }

    private static String motiveOf(IncidentResponse incident) {
        String cause = CAUSE_LABEL.getOrDefault(incident.cause(), "");
        if (incident.cause() == IncidentCause.ELECTRICITY && incident.hours() != null) {
            cause += " (" + incident.hours() + " h)";
        }
        String note = blank(incident.note()) ? "" : incident.note();
        if (cause.isEmpty()) return note;
        return note.isEmpty() ? cause : cause + " · " + note;
    }

    private static String nameOf(String actor) {
        return actor == null ? "" : actor;
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private record Row(LocalDate day, RowStatus status, List<Object> cells) {}
}

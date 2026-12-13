package com.ndzela.admin.payment;

import com.ndzela.admin.support.ExportSheets;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// /finance/history/{id}'s export: a driver's own rent calendar, with his details in the header and each day's type, status and motive.
class DriverRentCalendarExportTest extends AbstractPaymentApiTest {
    @Test
    void theCalendarShowsEveryDaysOwnTypeStatusAndMotiveWithTheDriverInTheHeader() throws Exception {
        LocalDate start = notSunday(LocalDate.now().minusDays(6));
        jdbc.update("update contracts set start_date = ? where driver_id = ?::uuid", start, driver);
        LocalDate halfDay = notSunday(start.plusDays(1));
        LocalDate stopDay = notSunday(start.plusDays(2));
        postJson("/api/v1/drivers/" + driver + "/incidents",
                "{\"day\":\"" + halfDay + "\",\"kind\":\"HALF_DAY\",\"cause\":\"OTHER\",\"note\":\"Panne électrique\"}", admin).andExpect(status().isCreated());
        postJson("/api/v1/drivers/" + driver + "/incidents",
                "{\"day\":\"" + stopDay + "\",\"kind\":\"STOP\",\"cause\":\"OTHER\",\"note\":\"Véhicule en garage\"}", admin).andExpect(status().isCreated());

        var rows = ExportSheets.rows(send(get("/api/v1/payments/accounts/" + driver + "/export"), accountant).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("historique-paiements.xlsx"))));

        String driverLine = line(rows, "Chauffeur : ");
        assertTrue(driverLine.contains("ATALIB AG Almousleck"), driverLine);
        String vehicleLine = line(rows, "Véhicule : ");
        assertTrue(vehicleLine.contains("Contrat N°"), vehicleLine);
        String contractLine = line(rows, "Depuis le ");
        assertTrue(contractLine.contains("Loyer journalier"), contractLine);

        DateTimeFormatter dayFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        List<String> halfDayRow = rowOf(rows, dayFormat.format(halfDay));
        assertEquals("Demi-journée", halfDayRow.get(1));
        assertTrue(halfDayRow.get(5).contains("Panne électrique"), halfDayRow.toString());
        assertFalse(halfDayRow.get(6).isBlank(), halfDayRow.toString());

        // A stop waives the day's rent entirely, so it never reaches AccountQueryService's days(): it must still show up here.
        List<String> stopRow = rowOf(rows, dayFormat.format(stopDay));
        assertEquals("Arrêt", stopRow.get(1));
        assertEquals("Loyer annulé", stopRow.get(2));
        assertTrue(stopRow.get(5).contains("Véhicule en garage"), stopRow.toString());

        send(get("/api/v1/payments/accounts/" + driver + "/export"), manager).andExpect(status().isForbidden());
        assertEquals(1, rows("select count(*) from audit_logs where action = 'PAYMENTS_EXPORTED' and target_id = ?", driver));
    }

    @Test
    void aFromAndToNarrowTheCalendarToThatPeriodAlone() throws Exception {
        LocalDate start = notSunday(LocalDate.now().minusDays(10));
        jdbc.update("update contracts set start_date = ? where driver_id = ?::uuid", start, driver);
        LocalDate from = start.plusDays(3);
        LocalDate to = start.plusDays(6);

        var rows = ExportSheets.rows(send(get("/api/v1/payments/accounts/" + driver + "/export?from=" + from + "&to=" + to), accountant)
                .andExpect(status().isOk()));

        DateTimeFormatter dayFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        List<LocalDate> days = rows.stream().filter(r -> !r.isEmpty() && r.get(0).matches("\\d{2}/\\d{2}/\\d{4}")).map(r -> LocalDate.parse(r.get(0), dayFormat)).toList();

        assertFalse(days.isEmpty());
        assertTrue(days.stream().noneMatch(day -> day.isBefore(from) || day.isAfter(to)), days.toString());
    }

    private static LocalDate notSunday(LocalDate day) {
        return day.getDayOfWeek() == DayOfWeek.SUNDAY ? day.minusDays(1) : day;
    }

    private static List<String> rowOf(List<List<String>> rows, String dayText) {
        return rows.stream().filter(r -> !r.isEmpty() && dayText.equals(r.get(0))).findFirst()
                .orElseThrow(() -> new AssertionError("No row for day " + dayText));
    }

    private static String line(List<List<String>> rows, String prefix) {
        return rows.stream().filter(r -> r.size() > 1 && r.get(1) != null && r.get(1).startsWith(prefix)).map(r -> r.get(1)).findFirst()
                .orElseThrow(() -> new AssertionError("No header line starts with \"" + prefix + "\""));
    }
}

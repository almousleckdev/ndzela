package com.ndzela.admin.payment;

import com.ndzela.admin.support.ExportSheets;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// /finance/history/{id}'s export: a driver's own rent calendar, with his details in the header and each day's status.
class DriverRentCalendarExportTest extends AbstractPaymentApiTest {
    @Test
    void theCalendarShowsEveryDaysOwnStatusWithTheDriverInTheHeader() throws Exception {
        LocalDate start = notSunday(LocalDate.now().minusDays(6));
        jdbc.update("update contracts set start_date = ? where driver_id = ?::uuid", start, driver);
        LocalDate halfDay = notSunday(start.plusDays(1));
        postJson("/api/v1/drivers/" + driver + "/incidents",
                "{\"day\":\"" + halfDay + "\",\"kind\":\"HALF_DAY\",\"cause\":\"OTHER\",\"note\":\"Panne électrique\"}", admin).andExpect(status().isCreated());

        var rows = ExportSheets.rows(send(get("/api/v1/payments/accounts/" + driver + "/export"), accountant).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("historique-paiements.xlsx"))));

        String driverLine = line(rows, "Chauffeur : ");
        assertTrue(driverLine.contains("ATALIB AG Almousleck"), driverLine);
        String vehicleLine = line(rows, "Véhicule : ");
        assertTrue(vehicleLine.contains("Contrat depuis le"), vehicleLine);

        String halfDayText = DateTimeFormatter.ofPattern("dd/MM/yyyy").format(halfDay);
        List<String> halfDayRow = rows.stream().filter(r -> !r.isEmpty() && halfDayText.equals(r.get(0))).findFirst().orElseThrow();
        assertTrue(halfDayRow.get(1).startsWith("Demi-journée"), halfDayRow.toString());

        send(get("/api/v1/payments/accounts/" + driver + "/export"), manager).andExpect(status().isForbidden());
        assertEquals(1, rows("select count(*) from audit_logs where action = 'PAYMENTS_EXPORTED' and target_id = ?", driver));
    }

    private static LocalDate notSunday(LocalDate day) {
        return day.getDayOfWeek() == DayOfWeek.SUNDAY ? day.minusDays(1) : day;
    }

    private static String line(List<List<String>> rows, String prefix) {
        return rows.stream().filter(r -> r.size() > 1 && r.get(1) != null && r.get(1).startsWith(prefix)).map(r -> r.get(1)).findFirst()
                .orElseThrow(() -> new AssertionError("No header line starts with \"" + prefix + "\""));
    }
}

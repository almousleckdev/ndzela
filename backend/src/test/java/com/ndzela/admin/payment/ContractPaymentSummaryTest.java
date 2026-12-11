package com.ndzela.admin.payment;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// What a vehicle's page needs for each of its past contracts: how many days were actually paid, and for how much.
class ContractPaymentSummaryTest extends AbstractPaymentApiTest {
    private String contractId() throws Exception {
        String body = send(get("/api/v1/contracts?driverId=" + driver), viewer).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$[0].id");
    }

    @Test
    void countsThePaidDayAndItsAmount() throws Exception {
        jdbc.update("update contracts set start_date = current_date - 30, end_date = current_date + 300, start_day_billable = false");
        pay(manager, 23000).andExpect(status().isCreated());

        send(get("/api/v1/payments/contracts/" + contractId() + "/summary"), viewer).andExpect(status().isOk())
                .andExpect(jsonPath("$.paidDays").value(1)).andExpect(jsonPath("$.paidAmount").value(23000));
    }
}

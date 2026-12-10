package com.ndzela.admin.driver.api;

import com.ndzela.admin.support.AbstractIntegrationTest;
import com.ndzela.admin.user.domain.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VehicleDriverControllerTest extends AbstractIntegrationTest {
    private User manager;
    private User caissier;
    private User maliManager;

    @BeforeEach
    void people() {
        manager = staff("ga.manager@ndzela.test", "GA", "GESTIONNAIRE");
        caissier = staff("ga.caissier@ndzela.test", "GA", "CAISSIER");
        maliManager = staff("ml.manager@ndzela.test", "ML", "GESTIONNAIRE");
    }

    private String createVehicleId() throws Exception {
        String body = """
                {"fleetNumber":"V-900","brand":"Dongfeng","model":"Berline","year":2026,"plate":"AA-90-AA","color":"Blanc",
                 "vin":null,"purchasePrice":15000000,"dailyRent":23000}""";
        String response = mvc.perform(post("/api/v1/vehicles").header("Authorization", bearer(manager)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(response, "$.id");
    }

    @Test
    void usageEndpointReturnsZeroForAFreshVehicle() throws Exception {
        String vehicleId = createVehicleId();

        mvc.perform(get("/api/v1/vehicles/" + vehicleId + "/usage").header("Authorization", bearer(manager)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usedDays").value(0));
    }

    @Test
    void usageEndpointRequiresVehiclesRead() throws Exception {
        String vehicleId = createVehicleId();

        mvc.perform(get("/api/v1/vehicles/" + vehicleId + "/usage").header("Authorization", bearer(caissier)))
                .andExpect(status().isForbidden());
    }

    @Test
    void usageEndpointIsScopedToTheCallersCountry() throws Exception {
        String gabonVehicleId = createVehicleId();

        mvc.perform(get("/api/v1/vehicles/" + gabonVehicleId + "/usage").header("Authorization", bearer(maliManager)))
                .andExpect(status().isNotFound());
    }
}

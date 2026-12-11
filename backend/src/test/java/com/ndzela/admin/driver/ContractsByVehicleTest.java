package com.ndzela.admin.driver;

import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Every contract a vehicle has ever had, newest first — what a vehicle's page needs to show its past drivers.
class ContractsByVehicleTest extends AbstractContractTest {
    @Test
    void listsEveryContractOnTheVehicleNewestFirst() throws Exception {
        String vehicle = newVehicle(manager);
        String firstDriver = id(createDriver(manager, DriverJson.create(vehicle, center)).andExpect(status().isCreated()));
        postJson("/api/v1/drivers/" + firstDriver + "/vehicle/remove", REASON, manager).andExpect(status().isOk());

        String secondDriver = id(createDriver(manager, DriverJson.create(vehicle, center)).andExpect(status().isCreated()));

        send(get("/api/v1/contracts?vehicleId=" + vehicle), viewer).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].driverId").value(secondDriver))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$[1].driverId").value(firstDriver))
                .andExpect(jsonPath("$[1].status").value("TERMINATED"));
    }

    @Test
    void aVehicleWithNoContractYetReturnsAnEmptyList() throws Exception {
        String vehicle = newVehicle(manager);

        send(get("/api/v1/contracts?vehicleId=" + vehicle), viewer).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }
}

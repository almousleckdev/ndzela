package com.ndzela.admin.contract.application;

import com.ndzela.admin.contract.domain.ContractKind;
import com.ndzela.admin.vehicle.domain.VehicleType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ContractKindsTest {

    @Test
    void aGabonCarResolvesToTheGabonCarKind() {
        assertEquals(ContractKind.GABON_CAR, ContractKinds.resolve("GA", VehicleType.CAR));
    }

    @Test
    void aMaliCarResolvesToTheMaliCarKind() {
        assertEquals(ContractKind.MALI_CAR, ContractKinds.resolve("ML", VehicleType.CAR));
    }

    @Test
    void aMaliMotoResolvesToTheMaliMotoKind() {
        assertEquals(ContractKind.MALI_MOTO, ContractKinds.resolve("ML", VehicleType.MOTO));
    }

    @Test
    void eachKindMapsToItsTemplateString() {
        assertEquals("GA-1", ContractKinds.templateOf(ContractKind.GABON_CAR));
        assertEquals("ML-CAR-1", ContractKinds.templateOf(ContractKind.MALI_CAR));
        assertEquals("ML-MOTO-1", ContractKinds.templateOf(ContractKind.MALI_MOTO));
    }
}

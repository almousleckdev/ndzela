package com.ndzela.admin.contract.application;

import com.ndzela.admin.contract.domain.ContractKind;
import com.ndzela.admin.vehicle.domain.VehicleType;

// Resolves which contract shape applies, and the template string that prints it.
final class ContractKinds {
    private ContractKinds() {
    }

    static ContractKind resolve(String countryCode, VehicleType vehicleType) {
        if (!"ML".equals(countryCode)) {
            return ContractKind.GABON_CAR;
        }
        return vehicleType == VehicleType.MOTO ? ContractKind.MALI_MOTO : ContractKind.MALI_CAR;
    }

    static String templateOf(ContractKind kind) {
        return switch (kind) {
            case GABON_CAR -> "GA-1";
            case MALI_CAR -> "ML-CAR-1";
            case MALI_MOTO -> "ML-MOTO-1";
        };
    }
}

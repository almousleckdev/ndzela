package com.ndzela.admin.contract.application.model;

import com.ndzela.admin.contract.domain.snapshot.ContractSnapshot;

import java.math.BigDecimal;
import java.util.UUID;

// What the driver feature hands over to open a contract. `usedDays`: the vehicle's already-elapsed
// billable days to carry over onto this contract (0 for the standard fresh contract).
public record ContractSeed(UUID countryId, UUID driverId, UUID vehicleId, BigDecimal dailyRent, BigDecimal deposit, ContractSnapshot snapshot, int usedDays) {
    public ContractSeed(UUID countryId, UUID driverId, UUID vehicleId, BigDecimal dailyRent, BigDecimal deposit, ContractSnapshot snapshot) {
        this(countryId, driverId, vehicleId, dailyRent, deposit, snapshot, 0);
    }
}

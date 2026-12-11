package com.ndzela.admin.driver.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

// dailyRent is optional: null keeps the vehicle's own rent, as before.
public record AssignVehicleRequest(@NotNull UUID vehicleId, @NotNull @DecimalMin("1") @Digits(integer = 14, fraction = 0) BigDecimal deposit, boolean carryOverUsedDays,
                                    @DecimalMin("1") @Digits(integer = 14, fraction = 0) BigDecimal dailyRent) {}

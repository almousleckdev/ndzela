package com.ndzela.admin.contract.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

// `usedDays`: a previously-used vehicle's already-elapsed billable days, to carry over onto the
// previewed contract (0, the default when absent, is the standard fresh contract). `dailyRent`:
// optional override of the vehicle's own rent, null to preview with the vehicle's rate.
public record ContractPreviewRequest(@NotNull UUID vehicleId, @NotNull @DecimalMin("1") @Digits(integer = 14, fraction = 0) BigDecimal deposit, @Min(0) @Max(1248) int usedDays,
                                      @DecimalMin("1") @Digits(integer = 14, fraction = 0) BigDecimal dailyRent) {}

package com.ndzela.admin.driver.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

// Step 4 of the wizard: unlike ContractInput (reused by the deposit-amend endpoint, where
// carry-over has no meaning), this shape is only ever for opening a brand new contract.
public record CreateContractInput(@NotNull @DecimalMin("1") @Digits(integer = 14, fraction = 0) BigDecimal deposit, boolean carryOverUsedDays) {}

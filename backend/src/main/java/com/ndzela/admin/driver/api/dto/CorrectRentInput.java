package com.ndzela.admin.driver.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

// Fixes a signed contract's daily rent when it was entered wrong at creation (ADR-0059, contracts:correct_rent).
public record CorrectRentInput(@NotNull @DecimalMin("1") @Digits(integer = 14, fraction = 0) BigDecimal dailyRent) {}

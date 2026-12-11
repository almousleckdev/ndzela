package com.ndzela.admin.payment.api.dto;

import java.math.BigDecimal;
import java.util.UUID;

// What was actually paid on one contract, active or already ended — for the vehicle page's contract history.
public record ContractPaymentSummary(UUID contractId, int paidDays, int unpaidDays, BigDecimal paidAmount) {}

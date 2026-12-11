package com.ndzela.admin.contract.api.dto;

import com.ndzela.admin.contract.domain.Contract;
import com.ndzela.admin.contract.domain.ContractStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record ContractResponse(
        UUID id, String contractNumber,
        ContractStatus status,
        UUID countryId,
        UUID driverId,
        UUID vehicleId,
        LocalDate startDate,
        LocalDate endDate,
        int billableDays,
        boolean startDayBillable,
        BigDecimal dailyRent,
        BigDecimal deposit,
        BigDecimal totalPrice,
        int revision,
        OffsetDateTime updatedAt,
        OffsetDateTime createdAt,
        OffsetDateTime endedAt,
        String endReason,
        String templateVersion,
        LocalDate ownershipStreakStartedAt,
        BigDecimal rentBeforeCorrection,
        LocalDate rentCorrectedFrom) {
    // Before ADR-0059 (rent correction): every existing caller that builds a ContractResponse directly
    // has no rent-correction history to supply.
    public ContractResponse(UUID id, String contractNumber, ContractStatus status, UUID countryId, UUID driverId, UUID vehicleId, LocalDate startDate, LocalDate endDate, int billableDays,
            boolean startDayBillable, BigDecimal dailyRent, BigDecimal deposit, BigDecimal totalPrice, int revision, OffsetDateTime updatedAt, OffsetDateTime createdAt, OffsetDateTime endedAt,
            String endReason, String templateVersion, LocalDate ownershipStreakStartedAt) {
        this(id, contractNumber, status, countryId, driverId, vehicleId, startDate, endDate, billableDays, startDayBillable, dailyRent, deposit, totalPrice, revision, updatedAt, createdAt,
                endedAt, endReason, templateVersion, ownershipStreakStartedAt, null, null);
    }

    public static ContractResponse from(Contract c) {
        return new ContractResponse(c.getId(), c.getContractNumber(), c.getStatus(), c.getCountryId(), c.getDriverId(), c.getVehicleId(), c.getStartDate(), c.getEndDate(), c.getBillableDays(),
                c.isStartDayBillable(), whole(c.getDailyRent()), whole(c.getDeposit()), whole(c.getTotalPrice()), c.getRevision(), c.getUpdatedAt(), c.getCreatedAt(), c.getEndedAt(),
                c.getEndReason(), c.getTemplateVersion(), c.getOwnershipStreakStartedAt(), whole(c.getRentBeforeCorrection()), c.getRentCorrectedFrom());
    }

    // Null for an open-ended contract's total price (Mali's); every other amount is always set.
    static BigDecimal whole(BigDecimal amount) {
        return amount == null ? null : amount.setScale(0, RoundingMode.HALF_UP);
    }
}

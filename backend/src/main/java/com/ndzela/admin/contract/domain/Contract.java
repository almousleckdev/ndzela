package com.ndzela.admin.contract.domain;

import com.ndzela.admin.tenant.TenantOwned;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "contracts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Contract extends TenantOwned {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "contract_number", nullable = false)
    private String contractNumber;

    @Column(name = "driver_id", nullable = false)
    private UUID driverId;

    @Column(name = "vehicle_id")
    private UUID vehicleId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ContractStatus status;

    @Column(name = "template_version", nullable = false)
    private String templateVersion;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    // Null for a Mali car/moto contract (tacitly renewed day to day, no fixed end).
    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "billable_days", nullable = false)
    private int billableDays;

    @Column(name = "start_day_billable", nullable = false)
    private boolean startDayBillable;

    @Column(name = "daily_rent", nullable = false)
    private BigDecimal dailyRent;

    // Set together, only by a rent correction (ADR-0059): the rent before the fix, and the first day
    // the new one applies. Null until a contract's rent is ever corrected.
    @Column(name = "rent_before_correction")
    private BigDecimal rentBeforeCorrection;

    @Column(name = "rent_corrected_from")
    private LocalDate rentCorrectedFrom;

    @Column(nullable = false)
    private BigDecimal deposit;

    // Null for a Mali car/moto contract (no fixed total to work towards).
    @Column(name = "total_price")
    private BigDecimal totalPrice;

    @Column(nullable = false)
    private String snapshot;

    @Column(name = "created_by", nullable = false)
    private String createdBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private OffsetDateTime createdAt;

    @Builder.Default
    @Column(nullable = false)
    private int revision = 0;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    @Column(name = "updated_by")
    private String updatedBy;

    @Column(name = "ended_at")
    private OffsetDateTime endedAt;

    @Column(name = "end_reason")
    private String endReason;

    // Only meaningful for a Mali moto contract: the day its current unbroken paid streak began,
    // reset to today whenever arrears reaches RED, and checked for the 18-month ownership transfer.
    @Column(name = "ownership_streak_started_at")
    private LocalDate ownershipStreakStartedAt;
}

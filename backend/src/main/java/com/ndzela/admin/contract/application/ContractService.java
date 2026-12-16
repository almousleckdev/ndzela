package com.ndzela.admin.contract.application;

import com.ndzela.admin.common.security.Actor;
import com.ndzela.admin.contract.domain.snapshot.SnapshotBailleur;
import com.ndzela.admin.audit.application.AuditService;
import com.ndzela.admin.common.exception.BusinessRuleViolationException;
import com.ndzela.admin.common.exception.ResourceNotFoundException;
import com.ndzela.admin.contract.api.dto.ContractResponse;
import com.ndzela.admin.contract.api.dto.ContractTerms;
import com.ndzela.admin.contract.application.model.ContractSeed;
import com.ndzela.admin.contract.domain.Contract;
import com.ndzela.admin.contract.domain.ContractKind;
import com.ndzela.admin.contract.domain.ContractRepository;
import com.ndzela.admin.contract.domain.snapshot.ContractSnapshot;
import com.ndzela.admin.contract.domain.ContractStatus;
import com.ndzela.admin.country.domain.Country;
import com.ndzela.admin.country.domain.CountryRepository;
import com.ndzela.admin.tenant.TenantHolder;
import com.ndzela.admin.vehicle.application.VehicleService;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ContractService {
    private final ContractRepository contracts;
    private final ContractNumbering numbering;
    private final CountryRepository countries;
    private final VehicleService vehicleService;
    private final ObjectMapper mapper;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public ContractTerms preview(UUID vehicleId, BigDecimal deposit, int usedDays, BigDecimal dailyRentOverride, LocalDate startDateOverride) {
        return preview(vehicleId, deposit, usedDays, dailyRentOverride, startDateOverride, Instant.now());
    }

    // Testable overload: the noon cutoff (ADR-0052) is decided from `now`, never read from the clock directly.
    // dailyRentOverride: null previews with the vehicle's own rent. startDateOverride: null previews with
    // today (what the contract would actually open with); a later date (ADR-0034) previews a full first
    // day, since today's noon cutoff does not apply to a day that has not started yet.
    ContractTerms preview(UUID vehicleId, BigDecimal deposit, int usedDays, BigDecimal dailyRentOverride, LocalDate startDateOverride, Instant now) {
        UUID countryId = TenantHolder.requireCountry();
        Country country = country(countryId);
        requireTemplate(country);
        ZoneId zone = ZoneId.of(country.getTimezone());
        var vehicle = vehicleService.get(vehicleId);
        ContractKind kind = ContractKinds.resolve(country.getCode(), vehicle.vehicleType());
        BigDecimal dailyRent = dailyRentOverride != null ? dailyRentOverride : vehicle.dailyRent();
        LocalDate today = today(now, zone);
        LocalDate start = startDateOverride != null ? startDateOverride : today;
        boolean startDayHalf = start.equals(today) && afterNoon(now, zone);
        return termsOf(kind, start, dailyRent, deposit, startDayHalf, usedDays);
    }

    // The financial shape of the contract: Gabon's staff-entered fixed-term deposit, or Mali's open-ended,
    // server-fixed one (the caller-supplied deposit is never trusted for Mali). `usedDays` (a previously-used
    // vehicle's already-elapsed billable days) only ever shortens Gabon's fixed-term shape; Mali's open-ended
    // kinds have no day count to shorten, so they ignore it.
    private static ContractTerms termsOf(ContractKind kind, LocalDate start, BigDecimal dailyRent, BigDecimal deposit, boolean startDayHalf, int usedDays) {
        return switch (kind) {
            case GABON_CAR -> ContractTerms.of(start, dailyRent, deposit, true, startDayHalf, usedDays);
            case MALI_CAR -> ContractTerms.openEnded(start, dailyRent, BigDecimal.ZERO);
            case MALI_MOTO -> ContractTerms.openEnded(start, dailyRent, new BigDecimal("23700"));
        };
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public ContractResponse open(ContractSeed seed) {
        return open(seed, Instant.now());
    }

    // Testable overload: the noon cutoff (ADR-0052) is decided from `now`, never read from the clock directly.
    ContractResponse open(ContractSeed seed, Instant now) {
        Country country = country(seed.countryId());
        requireTemplate(country);
        ZoneId zone = ZoneId.of(country.getTimezone());
        var vehicleType = vehicleService.get(seed.vehicleId()).vehicleType();
        ContractKind kind = ContractKinds.resolve(country.getCode(), vehicleType);
        ContractTerms terms = termsOf(kind, today(now, zone), seed.dailyRent(), seed.deposit(), afterNoon(now, zone), seed.usedDays());
        Contract contract = Contract.builder()
                .contractNumber(numbering.next(country))
                .driverId(seed.driverId())
                .vehicleId(seed.vehicleId())
                .status(ContractStatus.ACTIVE)
                .templateVersion(ContractKinds.templateOf(kind))
                .startDate(terms.startDate()).endDate(terms.endDate()).billableDays(terms.billableDays())
                .ownershipStreakStartedAt(terms.startDate())
                .startDayBillable(true)
                .dailyRent(terms.dailyRent()).deposit(terms.deposit()).totalPrice(terms.totalPrice())
                .snapshot(write(seed.snapshot().withBailleur(bailleur(country))))
                .createdBy(Actor.name())
                .build();
        try {
            contracts.saveAndFlush(contract);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessRuleViolationException("CONTRACT_ALREADY_ACTIVE", "This driver or this vehicle already has an active contract.");
        }
        boolean carriedOver = kind == ContractKind.GABON_CAR && seed.usedDays() > 0;
        audit.record("CONTRACT_CREATED", "CONTRACT", contract.getId().toString(), contract.getContractNumber(), seed.countryId(),
                "deposit " + terms.deposit().toPlainString() + ", rent " + terms.dailyRent().toPlainString() + (carriedOver ? ", " + seed.usedDays() + " jours repris" : ""));
        return ContractResponse.from(contract);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public ContractResponse amend(UUID contractId, BigDecimal newDeposit, ContractSnapshot current) {
        Contract contract = loadActive(contractId);
        BigDecimal deposit = ContractTerms.of(contract.getStartDate(), contract.getDailyRent(), newDeposit).deposit();
        BigDecimal previous = contract.getDeposit();
        if (current != null) {
            contract.setSnapshot(write(current.withBailleur(readSnapshot(contract).bailleur())));
        }
        contract.setDeposit(deposit);
        touch(contract);
        audit.record("CONTRACT_UPDATED", "CONTRACT", contract.getId().toString(), contract.getContractNumber(), contract.getCountryId(),
                "revision " + contract.getRevision() + ", deposit " + previous.setScale(0, java.math.RoundingMode.HALF_UP).toPlainString() + " -> " + deposit.toPlainString());
        return ContractResponse.from(contract);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public ContractResponse correctRent(UUID contractId, BigDecimal newDailyRent) {
        return correctRent(contractId, newDailyRent, Instant.now());
    }

    // Testable overload. Forward-only (ADR-0059): the old rent and today stay recorded so every day
    // already recorded before today keeps pricing at the old rent; only today and later use the new one.
    ContractResponse correctRent(UUID contractId, BigDecimal newDailyRent, Instant now) {
        if (newDailyRent == null || newDailyRent.signum() <= 0) {
            throw new BusinessRuleViolationException("DAILY_RENT_INVALID", "The daily rent must be positive.");
        }
        Contract contract = loadActive(contractId);
        Country country = country(TenantHolder.requireCountry());
        LocalDate today = today(now, ZoneId.of(country.getTimezone()));
        BigDecimal rent = newDailyRent.setScale(0, java.math.RoundingMode.HALF_UP);
        BigDecimal previous = contract.getDailyRent();
        contract.setRentBeforeCorrection(previous);
        contract.setRentCorrectedFrom(today);
        contract.setDailyRent(rent);
        touch(contract);
        audit.record("CONTRACT_RENT_CORRECTED", "CONTRACT", contract.getId().toString(), contract.getContractNumber(), contract.getCountryId(),
                "revision " + contract.getRevision() + ", rent " + previous.setScale(0, java.math.RoundingMode.HALF_UP).toPlainString() + " -> " + rent.toPlainString() + " from " + today);
        return ContractResponse.from(contract);
    }

    // The car is taken from the driver; the contract, its dates and its history stay and wait for the next car.
    @Transactional(propagation = Propagation.MANDATORY)
    public void detachVehicle(UUID driverId, String reason) {
        contracts.findByDriverIdAndStatus(driverId, ContractStatus.ACTIVE).ifPresent(contract -> {
            contract.setVehicleId(null);
            touch(contract);
            audit.record("CONTRACT_VEHICLE_REMOVED", "CONTRACT", contract.getId().toString(), contract.getContractNumber(), contract.getCountryId(),
                    "revision " + contract.getRevision() + ", reason: " + reason);
        });
    }

    // The same contract moves to another car (or to a car, after it had none); the rent, the dates and the number stay as signed.
    @Transactional(propagation = Propagation.MANDATORY)
    public ContractResponse changeVehicle(UUID contractId, UUID vehicleId, ContractSnapshot current) {
        Contract contract = loadActive(contractId);
        UUID previous = contract.getVehicleId();
        contract.setVehicleId(vehicleId);
        contract.setSnapshot(write(current.withBailleur(readSnapshot(contract).bailleur())));
        touch(contract);
        audit.record("CONTRACT_VEHICLE_CHANGED", "CONTRACT", contract.getId().toString(), contract.getContractNumber(), contract.getCountryId(),
                "revision " + contract.getRevision() + ", vehicle " + previous + " -> " + vehicleId);
        return ContractResponse.from(contract);
    }

    // Moves the start date; the end date follows (1 248 billable days). The caller checks that nothing is recorded yet.
    @Transactional(propagation = Propagation.MANDATORY)
    public ContractResponse reschedule(UUID contractId, LocalDate newStart) {
        Contract contract = loadActive(contractId);
        LocalDate previous = contract.getStartDate();
        ContractTerms terms = ContractTerms.of(newStart, contract.getDailyRent(), contract.getDeposit(), contract.isStartDayBillable(), false);
        contract.setStartDate(terms.startDate());
        contract.setEndDate(terms.endDate());
        touch(contract);
        audit.record("CONTRACT_RESCHEDULED", "CONTRACT", contract.getId().toString(), contract.getContractNumber(), contract.getCountryId(),
                "revision " + contract.getRevision() + ", start " + previous + " -> " + newStart);
        return ContractResponse.from(contract);
    }

    private Contract loadActive(UUID contractId) {
        Contract contract = contracts.findById(contractId).orElseThrow(() -> new ResourceNotFoundException("Contract not found."));
        if (contract.getStatus() != ContractStatus.ACTIVE) {
            throw new BusinessRuleViolationException("CONTRACT_NOT_ACTIVE", "Only an active contract can be updated.");
        }
        return contract;
    }

    private void touch(Contract contract) {
        contract.setRevision(contract.getRevision() + 1);
        contract.setUpdatedAt(OffsetDateTime.now());
        contract.setUpdatedBy(Actor.name());
        contracts.save(contract);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void deleteOfDriver(UUID driverId) {
        remove(contracts.findAllByDriverId(driverId));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void deleteOfVehicle(UUID vehicleId) {
        remove(contracts.findAllByVehicleId(vehicleId));
    }

    private void remove(List<Contract> found) {
        for (Contract contract : found) {
            audit.record("CONTRACT_DELETED", "CONTRACT", contract.getId().toString(), contract.getContractNumber(), contract.getCountryId(), "status " + contract.getStatus());
        }
        contracts.deleteAll(found);
        contracts.flush();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void terminateActive(UUID driverId, String reason) {
        contracts.findByDriverIdAndStatus(driverId, ContractStatus.ACTIVE).ifPresent(contract -> {
            contract.setStatus(ContractStatus.TERMINATED);
            contract.setEndedAt(OffsetDateTime.now());
            contract.setEndReason(reason);
            contracts.save(contract);
            audit.record("CONTRACT_TERMINATED", "CONTRACT", contract.getId().toString(), contract.getContractNumber(), contract.getCountryId(), "reason: " + reason);
        });
    }

    // Mali moto: arrears reached RED, so the unbroken-payment streak towards ownership transfer restarts.
    @Transactional(propagation = Propagation.MANDATORY)
    public void resetOwnershipStreak(UUID contractId, LocalDate today) {
        Contract contract = loadActive(contractId);
        contract.setOwnershipStreakStartedAt(today);
        contracts.save(contract);
        audit.record("CONTRACT_OWNERSHIP_STREAK_RESET", "CONTRACT", contract.getId().toString(), contract.getContractNumber(), contract.getCountryId(), "reset at " + today);
    }

    // Mali moto: 18 unbroken months of payment reached — the driver now owns the vehicle.
    @Transactional(propagation = Propagation.MANDATORY)
    public void completeWithOwnershipTransfer(UUID contractId) {
        Contract contract = loadActive(contractId);
        contract.setStatus(ContractStatus.COMPLETED);
        contract.setEndedAt(OffsetDateTime.now());
        contracts.save(contract);
        audit.record("CONTRACT_OWNERSHIP_TRANSFERRED", "CONTRACT", contract.getId().toString(), contract.getContractNumber(), contract.getCountryId(),
                "transfert de propriété : 18 mois de paiement sans rupture");
    }

    @Transactional(readOnly = true)
    public List<ContractResponse> ofDriver(UUID driverId) {
        return contracts.findAllByDriverIdOrderByCreatedAtDescIdDesc(driverId).stream().map(ContractResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ContractResponse> ofVehicle(UUID vehicleId) {
        return contracts.findAllByVehicleIdOrderByCreatedAtDescIdDesc(vehicleId).stream().map(ContractResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<UUID> activeIds(int page, int size) {
        return contracts.findAllByStatus(ContractStatus.ACTIVE, org.springframework.data.domain.PageRequest.of(page, size, org.springframework.data.domain.Sort.by("createdAt", "id")))
                .map(Contract::getId).getContent();
    }

    @Transactional(readOnly = true)
    public ContractResponse get(UUID id) {
        return ContractResponse.from(load(id));
    }

    @Transactional(readOnly = true)
    public Map<UUID, ContractResponse> activeOf(Collection<UUID> driverIds) {
        if (driverIds.isEmpty()) {
            return Map.of();
        }
        return contracts.findAllByDriverIdInAndStatus(driverIds, ContractStatus.ACTIVE).stream()
                .collect(Collectors.toMap(Contract::getDriverId, ContractResponse::from, (a, b) -> a));
    }

    Contract load(UUID id) {
        return contracts.findById(id).orElseThrow(() -> new ResourceNotFoundException("Contract not found."));
    }

    ContractSnapshot readSnapshot(Contract contract) {
        try {
            return mapper.readValue(contract.getSnapshot(), ContractSnapshot.class);
        } catch (JacksonException e) {
            throw new IllegalStateException("Unreadable contract snapshot " + contract.getId(), e);
        }
    }

    private String write(ContractSnapshot snapshot) {
        try {
            return mapper.writeValueAsString(snapshot);
        } catch (JacksonException e) {
            throw new IllegalStateException(e);
        }
    }

    private static SnapshotBailleur bailleur(Country c) {
        return new SnapshotBailleur(c.getLegalName(), c.getLegalForm(), c.getHeadOffice(), c.getRegistryNumber(), c.getLegalPhone(), c.getLegalEmail(), c.getSigningCity());
    }

    private Country country(UUID id) {
        return countries.findById(id).orElseThrow();
    }

    private static void requireTemplate(Country country) {
        if (country.getContractPrefix() == null) {
            throw new BusinessRuleViolationException("CONTRACT_TEMPLATE_UNAVAILABLE", "There is no contract template for this country yet.");
        }
    }

    private static LocalDate today(Instant now, ZoneId zone) {
        return now.atZone(zone).toLocalDate();
    }

    // Noon is the cutoff decided for the contract's start day (ADR-0052): before it, a full day; from it on, a half day.
    private static boolean afterNoon(Instant now, ZoneId zone) {
        return !now.atZone(zone).toLocalTime().isBefore(LocalTime.NOON);
    }
}

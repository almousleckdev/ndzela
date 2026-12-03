package com.ndzela.admin.payment.application;

import com.ndzela.admin.common.text.Strings;
import com.ndzela.admin.common.security.Actor;
import com.ndzela.admin.audit.application.AuditService;
import com.ndzela.admin.common.exception.BusinessRuleViolationException;
import com.ndzela.admin.common.exception.ResourceNotFoundException;
import com.ndzela.admin.contract.api.dto.ContractResponse;
import com.ndzela.admin.contract.application.ContractService;
import com.ndzela.admin.driver.application.DriverArrearsService;
import com.ndzela.admin.driver.application.model.DriverRef;
import com.ndzela.admin.payment.api.dto.PaymentResult;
import com.ndzela.admin.payment.api.dto.RecordPaymentRequest;
import com.ndzela.admin.payment.api.dto.WaiverRequest;
import com.ndzela.admin.payment.application.model.AccountState;
import com.ndzela.admin.payment.domain.LedgerEntry;
import com.ndzela.admin.payment.application.ChosenDays.PayableDay;
import com.ndzela.admin.payment.domain.LedgerEntryDay;
import com.ndzela.admin.payment.domain.LedgerEntryDayKind;
import com.ndzela.admin.payment.domain.LedgerEntryDayRepository;
import com.ndzela.admin.payment.domain.LedgerEntryRepository;
import com.ndzela.admin.payment.domain.LedgerEntryType;
import com.ndzela.admin.payment.domain.PaymentMethod;
import com.ndzela.admin.tenant.TenantHolder;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

// Records what drivers pay and the corrections (reversals, waivers).
@Service
@RequiredArgsConstructor
public class PaymentService {
    private final LedgerEntryRepository ledger;
    private final LedgerEntryDayRepository days;
    private final DriverArrearsService driverArrears;
    private final ContractService contractService;
    private final PaymentOperatorService operators;
    private final AccountService accounts;
    private final PaymentQueryService queries;
    private final AuditService audit;

    @Transactional
    public PaymentResult record(RecordPaymentRequest request) {
        return record(request, Actor.name());
    }

    // Rent is paid with a mobile-money operator of the caller's country
    @Transactional
    public PaymentResult record(RecordPaymentRequest request, String recordedBy) {
        driverArrears.lock(request.driverId());
        if (operators.listActive().stream().noneMatch(operator -> operator.code().equals(request.method().name()))) {
            throw new BusinessRuleViolationException("PAYMENT_METHOD_NOT_ALLOWED", "Rent is paid with one of the mobile-money operators of the country.");
        }
        return recordCollected(request, recordedBy);
    }

    // Money already collected is recorded whatever staff changed since, such as switching its operator off
    @Transactional
    public PaymentResult recordCollected(RecordPaymentRequest request, String recordedBy) {
        DriverRef driver = driverArrears.lock(request.driverId());
        var existing = ledger.findByRequestId(request.requestId());
        if (existing.isPresent()) {
            return result(existing.get(), driver, activeContract(driver));
        }
        if (request.reference() == null || request.reference().isBlank()) {
            throw new BusinessRuleViolationException("PAYMENT_REFERENCE_REQUIRED", "The transaction reference is required.");
        }
        ContractResponse contract = activeContract(driver);
        String reference = Strings.blankToNull(request.reference());
        ledger.lockReference(driver.countryId() + ":" + request.method() + ":" + reference.toLowerCase(Locale.ROOT));
        if (ledger.existsActivePayment(request.method(), reference)) {
            throw new BusinessRuleViolationException("PAYMENT_REFERENCE_ALREADY_USED", "This transaction reference has already been recorded.");
        }
        List<PayableDay> picked = request.hasDays() ? ChosenDays.pick(accounts.state(driver.countryId(), contract, Instant.now()), request.days()) : List.of();
        BigDecimal amount = picked.isEmpty() ? request.amount() : picked.stream().map(PayableDay::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        LedgerEntry draft = entry(driver, contract, LedgerEntryType.PAYMENT, amount).selectedDays(picked.isEmpty() ? null : picked.stream().map(PayableDay::day).toList())
                .method(request.method()).reference(reference).requestId(request.requestId()).recordedBy(recordedBy).build();
        Instant paidAt = draft.getCreatedAt().toInstant();
        AccountState before = accounts.state(driver.countryId(), contract, paidAt);
        LedgerEntry entry = save(draft);
        if (picked.isEmpty()) {
            saveSettledDays(entry, before, accounts.state(driver.countryId(), contract, paidAt));
        } else {
            saveChosenDays(entry, picked);
        }
        audit.record("PAYMENT_RECORDED", "DRIVER", driver.id().toString(), driver.fullName(), driver.countryId(),
                amount.toPlainString() + " " + request.method() + (entry.getReference() == null ? "" : ", ref " + entry.getReference())
                        + (picked.isEmpty() ? "" : ", days " + picked.stream().map(day -> day.day().toString()).collect(Collectors.joining(","))));
        recordOverage(driver, contract, request.hoursUsed(), recordedBy);
        return result(entry, driver, contract);
    }

    // Mali car's 14h cap: hours beyond it are billed at 2500 FCFA each, as its own ledger line.
    private static final int CAR_HOUR_CAP = 14;
    private static final BigDecimal OVERAGE_RATE = new BigDecimal("2500");

    private void recordOverage(DriverRef driver, ContractResponse contract, Integer hoursUsed, String recordedBy) {
        if (hoursUsed == null || hoursUsed <= CAR_HOUR_CAP || !"ML-CAR-1".equals(contract.templateVersion())) {
            return;
        }
        BigDecimal amount = BigDecimal.valueOf(hoursUsed - CAR_HOUR_CAP).multiply(OVERAGE_RATE);
        save(entry(driver, contract, LedgerEntryType.OVERAGE, amount).recordedBy(recordedBy).build());
    }

    // Freezes which days this payment settled, for the receipt and the history
    private void saveSettledDays(LedgerEntry entry, AccountState before, AccountState after) {
        PaymentDayAllocator.allocate(before, after, entry.getCreatedAt().toInstant()).forEach(day -> days.save(LedgerEntryDay.builder().ledgerEntryId(entry.getId())
                .businessDay(day.day()).kind(day.kind()).amount(day.amount()).paidOnTime(day.onTime()).build()));
    }

    // Whether the money received is exactly the cost of the chosen days, all still payable (staff may have paid one meanwhile).
    // Chosen days are recorded at their full cost, so any other amount is recorded oldest first instead. Never throws.
    @Transactional(readOnly = true)
    public boolean paysInFull(UUID driverId, List<LocalDate> days, BigDecimal paid) {
        try {
            DriverRef driver = driverArrears.get(driverId);
            return ChosenDays.pick(accounts.state(driver.countryId(), activeContract(driver), Instant.now()), days).stream()
                    .map(PayableDay::total).reduce(BigDecimal.ZERO, BigDecimal::add).compareTo(paid) == 0;
        } catch (BusinessRuleViolationException e) {
            return false;
        }
    }

    private void saveChosenDays(LedgerEntry entry, List<PayableDay> picked) {
        Instant paidAt = entry.getCreatedAt().toInstant();
        picked.forEach(day -> {
            days.save(LedgerEntryDay.builder().ledgerEntryId(entry.getId()).businessDay(day.day()).kind(LedgerEntryDayKind.RENT).amount(day.rent()).paidOnTime(!paidAt.isAfter(day.due())).build());
            if (day.penalty().signum() > 0) {
                days.save(LedgerEntryDay.builder().ledgerEntryId(entry.getId()).businessDay(day.day()).kind(LedgerEntryDayKind.PENALTY).amount(day.penalty())
                        .paidOnTime(!paidAt.isAfter(day.due().plus(AccountCalculator.URGENT))).build());
            }
        });
    }

    // The aggregator's fee the driver paid on top of a payment
    @Transactional
    public void recordProviderFee(UUID driverId, UUID contractId, BigDecimal fee, PaymentMethod method, String reference, UUID requestId) {
        TenantHolder.requireCountry();
        driverArrears.lock(driverId);
        if (ledger.findByRequestId(requestId).isPresent()) {
            return;
        }
        save(LedgerEntry.builder().contractId(contractId).driverId(driverId).type(LedgerEntryType.FEE).amount(fee).method(method).reference(reference)
                .requestId(requestId).reason("Frais PVit").recordedBy(PaymentIntentStore.AUTOMATIC).createdAt(OffsetDateTime.now()).build());
    }

    @Transactional
    public PaymentResult reverse(UUID entryId, String reason) {
        LedgerEntry original = ledger.findById(entryId).orElseThrow(() -> new ResourceNotFoundException("Ledger entry not found."));
        DriverRef driver = driverArrears.lock(original.getDriverId());
        if (original.getType() != LedgerEntryType.PAYMENT && original.getType() != LedgerEntryType.WAIVER) {
            throw new BusinessRuleViolationException("ENTRY_NOT_REVERSIBLE", "Only a payment or a waiver can be reversed.");
        }
        if (ledger.existsByReversesEntryId(entryId)) {
            throw new BusinessRuleViolationException("ENTRY_ALREADY_REVERSED", "This entry has already been reversed.");
        }
        ContractResponse contract = contractService.get(original.getContractId());
        LedgerEntry reversal = save(LedgerEntry.builder().contractId(contract.id()).driverId(driver.id()).type(LedgerEntryType.REVERSAL).amount(original.getAmount())
                .reversesEntryId(entryId).reason(reason.trim()).recordedBy(Actor.name()).createdAt(OffsetDateTime.now()).build());
        audit.record("PAYMENT_REVERSED", "DRIVER", driver.id().toString(), driver.fullName(), driver.countryId(), original.getAmount().toPlainString() + ", reason: " + reason.trim());
        return result(reversal, driver, contract.status().name().equals("ACTIVE") ? contract : null);
    }

    @Transactional
    public PaymentResult waive(WaiverRequest request) {
        DriverRef driver = driverArrears.lock(request.driverId());
        ContractResponse contract = activeContract(driver);
        LedgerEntry entry = save(entry(driver, contract, LedgerEntryType.WAIVER, request.amount()).reason(request.reason().trim()).build());
        audit.record("ARREARS_WAIVED", "DRIVER", driver.id().toString(), driver.fullName(), driver.countryId(), request.amount().toPlainString() + ", reason: " + request.reason().trim());
        return result(entry, driver, contract);
    }

    private LedgerEntry.LedgerEntryBuilder entry(DriverRef driver, ContractResponse contract, LedgerEntryType type, BigDecimal amount) {
        TenantHolder.requireCountry();
        return LedgerEntry.builder().contractId(contract.id()).driverId(driver.id()).type(type).amount(amount).recordedBy(Actor.name()).createdAt(OffsetDateTime.now());
    }

    private LedgerEntry save(LedgerEntry entry) {
        try {
            return ledger.saveAndFlush(entry);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessRuleViolationException("ENTRY_ALREADY_REVERSED", "This entry has already been reversed.");
        }
    }

    private ContractResponse activeContract(DriverRef driver) {
        ContractResponse contract = contractService.activeOf(List.of(driver.id())).get(driver.id());
        if (contract == null) {
            throw new BusinessRuleViolationException("NO_ACTIVE_CONTRACT", "This driver has no active contract.");
        }
        return contract;
    }

    private PaymentResult result(LedgerEntry entry, DriverRef driver, ContractResponse contract) {
        if (contract == null) {
            return new PaymentResult(queries.toResponse(entry, driver), driver.level(), driver.overdueAmount(), BigDecimal.ZERO);
        }
        AccountState state = accounts.refresh(driver, contract, Instant.now());
        return new PaymentResult(queries.toResponse(entry, driver), state.level(), state.overdueAmount(), state.credit());
    }
}

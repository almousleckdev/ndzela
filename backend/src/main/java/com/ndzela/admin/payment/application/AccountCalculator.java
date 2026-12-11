package com.ndzela.admin.payment.application;

import com.ndzela.admin.payment.application.model.AccountCharge;
import com.ndzela.admin.payment.application.model.AccountDay;
import com.ndzela.admin.payment.application.model.AccountEntry;
import com.ndzela.admin.payment.application.model.AccountIncident;
import com.ndzela.admin.payment.application.model.AccountInput;
import com.ndzela.admin.payment.application.model.AccountLeave;
import com.ndzela.admin.payment.application.model.AccountState;
import com.ndzela.admin.payment.domain.DayStatus;
import com.ndzela.admin.driver.domain.ArrearsLevel;
import com.ndzela.admin.payment.domain.DayIncidentKind;
import com.ndzela.admin.payment.domain.DeadlineRule;
import com.ndzela.admin.payment.domain.LedgerEntryType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// The state of one contract's account, computed from its terms.
public final class AccountCalculator {
    static final Duration URGENT = Duration.ofHours(48);

    private AccountCalculator() {}

    public static AccountState compute(AccountInput in) {
        Set<UUID> reversed = new HashSet<>();
        in.entries().stream().filter(e -> e.type() == LedgerEntryType.REVERSAL && e.reverses() != null).forEach(e -> reversed.add(e.reverses()));
        List<AccountEntry> allCredits = in.entries().stream().filter(e -> (e.type() == LedgerEntryType.PAYMENT || e.type() == LedgerEntryType.WAIVER) && !reversed.contains(e.id()))
                .sorted(Comparator.comparing(AccountEntry::at)).toList();
        // A payment that chose its days settles those days alone; the other credits settle the rest oldest first.
        Map<LocalDate, Instant> chosen = new HashMap<>();
        allCredits.stream().filter(e -> !e.selectedDays().isEmpty()).forEach(e -> e.selectedDays().forEach(d -> chosen.putIfAbsent(d, e.at())));
        List<AccountEntry> credits = allCredits.stream().filter(e -> e.selectedDays().isEmpty()).toList();

        List<AccountCharge> charges = new ArrayList<>();
        List<AccountCharge> awaiting = new ArrayList<>();
        LocalDate today = in.now().atZone(in.zone()).toLocalDate();
        // An open-ended contract (Mali, no fixed end) has no `contractEnd` to bound by; `today` never binds tighter than it would.
        LocalDate last = min(in.contractEnd() == null ? today : in.contractEnd(), in.endedOn() == null ? today : in.endedOn(), today);
        List<LocalDate> rentDays = new ArrayList<>();
        LocalDate firstRentDay = in.startDayBillable() ? in.contractStart() : in.contractStart().plusDays(1);
        for (LocalDate day = firstRentDay; !day.isAfter(last); day = day.plusDays(1)) {
            if (day.getDayOfWeek() == DayOfWeek.SUNDAY || onLeave(in.leaves(), day) || in.cancelledDays().contains(day) || in.pushedDays().containsKey(day)) {
                continue;
            }
            rentDays.add(day);
        }
        // Days pushed to the end of the contract are charged on their new day, which comes after the contract end.
        LocalDate lastPushed = min(today, in.endedOn() == null ? today : in.endedOn(), today);
        in.pushedDays().values().stream().sorted().filter(day -> !day.isAfter(lastPushed) && !in.cancelledDays().contains(day) && !in.pushedDays().containsKey(day)).forEach(rentDays::add);
        for (LocalDate day : rentDays) {
            BigDecimal rent = rentOf(day, in);
            if (rent.signum() == 0) {
                continue;
            }
            Instant due = dueAt(day, in.zone(), in.deadlineRule());
            if (!due.isAfter(in.now())) {
                charges.add(new AccountCharge(day, due, rent, false));
            } else {
                awaiting.add(new AccountCharge(day, due, rent, false)); // the day has started, its deadline has not come
            }
        }
        for (AccountEntry e : in.entries()) {
            if (e.type() == LedgerEntryType.PENALTY && e.businessDay() != null && !in.cancelledDays().contains(e.businessDay())) {
                charges.add(new AccountCharge(e.businessDay(), dueAt(e.businessDay(), in.zone(), in.deadlineRule()).plus(URGENT), e.amount(), true));
            }
        }
        // A day's penalty is settled right after its rent, so paying a day pays its penalty too.
        charges.sort(Comparator.comparing(AccountCharge::day).thenComparing(AccountCharge::penalty));

        BigDecimal totalCredit = credits.stream().map(AccountEntry::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<AccountDay> days = new ArrayList<>();
        List<LocalDate> penaltyDays = new ArrayList<>();
        List<AccountCharge> unpaidCharges = new ArrayList<>();
        Set<LocalDate> penalised = new HashSet<>();
        in.entries().stream().filter(e -> e.type() == LedgerEntryType.PENALTY).forEach(e -> penalised.add(e.businessDay()));
        BigDecimal cumulative = BigDecimal.ZERO;
        BigDecimal covered = BigDecimal.ZERO;
        BigDecimal overdue = BigDecimal.ZERO;
        Instant oldest = null;
        int onTime = 0;
        int late = 0;
        int unpaid = 0;
        for (AccountCharge charge : charges) {
            Instant picked = chosen.get(charge.day());
            if (picked == null) {
                cumulative = cumulative.add(charge.amount());
            }
            Instant settled = picked != null ? picked : settlementTime(credits, cumulative);
            if (settled != null) {
                covered = picked != null ? covered : cumulative;
            } else {
                overdue = overdue.add(charge.amount());
                unpaidCharges.add(charge);
                oldest = oldest == null || charge.due().isBefore(oldest) ? charge.due() : oldest;
            }
            if (charge.penalty()) {
                continue;
            }
            DayStatus status = settled == null ? DayStatus.UNPAID : settled.isAfter(charge.due()) ? DayStatus.PAID_LATE : DayStatus.PAID_ON_TIME;
            days.add(new AccountDay(charge.day(), charge.due(), charge.amount(), status, settled));
            switch (status) {
                case PAID_ON_TIME -> onTime++;
                case PAID_LATE -> late++;
                case UNPAID -> {
                    unpaid++;
                    if (!in.now().isBefore(charge.due().plus(URGENT)) && !penalised.contains(charge.day())) {
                        penaltyDays.add(charge.day());
                    }
                }
            }
        }
        // Rent that is owed but not late yet comes after everything already due: credits left over cover it first.
        int awaitingDays = 0;
        BigDecimal awaitingAmount = BigDecimal.ZERO;
        List<AccountCharge> awaitingUnpaid = new ArrayList<>();
        BigDecimal ahead = cumulative;
        for (AccountCharge charge : awaiting) {
            if (chosen.containsKey(charge.day())) {
                continue;
            }
            ahead = ahead.add(charge.amount());
            if (settlementTime(credits, ahead) == null) {
                awaitingDays++;
                awaitingAmount = awaitingAmount.add(charge.amount());
                awaitingUnpaid.add(charge);
            }
        }
        return new AccountState(days, overdue, totalCredit.subtract(covered).max(BigDecimal.ZERO), oldest, levelOf(unpaid), penaltyDays, onTime, late, unpaid,
                awaitingDays, awaitingAmount, List.copyOf(unpaidCharges), creditsOf(allCredits, LedgerEntryType.PAYMENT), creditsOf(allCredits, LedgerEntryType.WAIVER), List.copyOf(awaitingUnpaid));
    }

    private static BigDecimal creditsOf(List<AccountEntry> credits, LedgerEntryType type) {
        return credits.stream().filter(e -> e.type() == type).map(AccountEntry::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // Like the previous platform's screen: one unpaid day is a reminder, two are urgent, three or more are critical (suspension).
    static ArrearsLevel levelOf(int unpaidDays) {
        if (unpaidDays <= 0) return ArrearsLevel.NONE;
        if (unpaidDays == 1) return ArrearsLevel.YELLOW;
        if (unpaidDays == 2) return ArrearsLevel.DARK_YELLOW;
        return ArrearsLevel.RED;
    }

    // A stop means no rent that day, a half day means half of it; any other day is the full rent.
    private static BigDecimal rentOf(LocalDate day, AccountInput in) {
        BigDecimal full = fullRentOf(day, in);
        for (AccountIncident incident : in.incidents()) {
            if (incident.day().equals(day)) {
                return incident.kind() == DayIncidentKind.STOP ? BigDecimal.ZERO : full.divide(BigDecimal.valueOf(2), 0, RoundingMode.HALF_UP);
            }
        }
        // The contract's own start day (when it is billable, ADR-0052) is a half day when signed from noon on.
        if (in.startDayBillable() && day.equals(in.contractStart()) && isAfterNoonAtSigning(in)) {
            return full.divide(BigDecimal.valueOf(2), 0, RoundingMode.HALF_UP);
        }
        return full;
    }

    // ADR-0059: a rent correction is forward-only, so a day due before the changeover is still priced
    // at the rent that was actually in force that day, never at a later correction.
    private static BigDecimal fullRentOf(LocalDate day, AccountInput in) {
        return in.rentCorrectedFrom() != null && day.isBefore(in.rentCorrectedFrom()) ? in.rentBeforeCorrection() : in.dailyRent();
    }

    private static boolean isAfterNoonAtSigning(AccountInput in) {
        return !in.contractCreatedAt().atZoneSameInstant(in.zone()).toLocalTime().isBefore(LocalTime.NOON);
    }

    // When a day's rent is due, per its contract kind's own deadline rule (Gabon noon the next day, Mali
    // car end of day, Mali moto 9am the next day), though it can be paid from midnight of its own day.
    static Instant dueAt(LocalDate day, ZoneId zone, DeadlineRule rule) {
        return day.plusDays(rule.dayOffset()).atTime(rule.time()).atZone(zone).toInstant();
    }

    // When the credits first covered the given cumulative charges, or null when they never did.
    private static Instant settlementTime(List<AccountEntry> credits, BigDecimal cumulativeCharge) {
        BigDecimal running = BigDecimal.ZERO;
        for (AccountEntry credit : credits) {
            running = running.add(credit.amount());
            if (running.compareTo(cumulativeCharge) >= 0) {
                return credit.at();
            }
        }
        return null;
    }

    private static boolean onLeave(List<AccountLeave> leaves, LocalDate day) {
        return leaves.stream().anyMatch(l -> !day.isBefore(l.from()) && !day.isAfter(l.to()));
    }

    private static LocalDate min(LocalDate a, LocalDate b, LocalDate c) {
        return a.isBefore(b) ? (a.isBefore(c) ? a : c) : (b.isBefore(c) ? b : c);
    }
}

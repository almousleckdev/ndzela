package com.ndzela.admin.payment.application;

import com.ndzela.admin.payment.application.model.AccountCharge;
import com.ndzela.admin.payment.application.model.AccountState;
import com.ndzela.admin.payment.application.model.PaidDay;
import com.ndzela.admin.payment.domain.LedgerEntryDayKind;

import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

// The charges a payment settled: owed or open before it, neither after it
public final class PaymentDayAllocator {
    private PaymentDayAllocator() {}

    public static List<PaidDay> allocate(AccountState before, AccountState after, Instant paidAt) {
        List<AccountCharge> left = owed(after);
        return owed(before).stream()
                .filter(charge -> left.stream().noneMatch(remaining -> same(remaining, charge)))
                .map(charge -> new PaidDay(charge.day(), charge.penalty() ? LedgerEntryDayKind.PENALTY : LedgerEntryDayKind.RENT, charge.amount(), !paidAt.isAfter(charge.due())))
                .toList();
    }

    private static List<AccountCharge> owed(AccountState state) {
        return Stream.concat(state.unpaidCharges().stream(), state.awaitingCharges().stream()).toList();
    }

    private static boolean same(AccountCharge a, AccountCharge b) {
        return a.day().equals(b.day()) && a.penalty() == b.penalty();
    }
}

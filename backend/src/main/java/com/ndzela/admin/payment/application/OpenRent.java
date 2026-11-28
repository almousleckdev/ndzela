package com.ndzela.admin.payment.application;

import com.ndzela.admin.payment.application.model.AccountCharge;
import com.ndzela.admin.payment.application.model.AccountState;

import java.time.LocalDate;
import java.util.List;

// Rent of a day that has ended, still unpaid and not late yet (on Sunday morning: Saturday's)
public final class OpenRent {
    private OpenRent() {}

    public static List<AccountCharge> ofEarlierDays(AccountState state, LocalDate today) {
        return state.awaitingCharges().stream().filter(charge -> charge.day().isBefore(today)).toList();
    }
}

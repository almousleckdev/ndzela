package com.ndzela.admin.freecharging.application;

import com.ndzela.admin.charging.application.IdTagLinkService;
import com.ndzela.admin.driver.application.DriverArrearsService;
import com.ndzela.admin.driver.application.model.DriverRef;
import com.ndzela.admin.driver.domain.DriverStatus;
import com.ndzela.admin.freecharging.domain.FreeChargingWindow;
import com.ndzela.admin.payment.application.AccountService;
import com.ndzela.admin.payment.application.OpenRentRule;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

// Only an active gratuité driver, and only on the free day, may pay yesterday's rent before it is late (ADR-0050).
@Service
@RequiredArgsConstructor
public class FreeChargingRentGate implements OpenRentRule {
    private final FreeChargingAgreementService agreements;
    private final IdTagLinkService links;
    private final DriverArrearsService drivers;
    private final AccountService accounts;
    private final FreeChargingWindow window;

    @Override
    public boolean applies(UUID driverId, Instant now) {
        DriverRef driver = drivers.get(driverId);
        LocalDate today = now.atZone(accounts.zoneOf(driver.countryId())).toLocalDate();
        return driver.status() == DriverStatus.ACTIVE
                && links.linkedCustomerId(driverId).isPresent()
                && today.getDayOfWeek() == window.setting().day()
                && agreements.findActiveFor(driverId).filter(agreement -> agreement.covers(today)).isPresent();
    }
}

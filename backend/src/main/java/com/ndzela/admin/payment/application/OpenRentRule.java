package com.ndzela.admin.payment.application;

import java.time.Instant;
import java.util.UUID;

// Says whether a driver may pay yesterday's still open rent now (ADR-0050). Implemented by free charging, which already depends on payment.
public interface OpenRentRule {
    boolean applies(UUID driverId, Instant now);
}

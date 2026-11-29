package com.ndzela.admin.freecharging.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

// Every free charge of one driver, newest first, with its totals. Power-cut top-ups count too: Zella feeds them as free Sunday sessions.
public record FreeChargingHistory(UUID driverId, String driverName, int total, BigDecimal totalEnergyKwh, Instant firstUsedAt, Instant lastUsedAt,
                                  List<FreeChargingUse> items) {
    static FreeChargingHistory of(UUID driverId, String driverName, List<FreeChargingUse> newestFirst) {
        List<Instant> starts = newestFirst.stream().map(FreeChargingUse::startedAt).filter(Objects::nonNull).sorted().toList();
        BigDecimal energy = newestFirst.stream().map(FreeChargingUse::energyKwh).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new FreeChargingHistory(driverId, driverName, newestFirst.size(), energy,
                starts.isEmpty() ? null : starts.get(0), starts.isEmpty() ? null : starts.get(starts.size() - 1), newestFirst);
    }
}

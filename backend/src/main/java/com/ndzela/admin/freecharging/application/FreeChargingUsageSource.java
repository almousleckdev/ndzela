package com.ndzela.admin.freecharging.application;

import org.springframework.data.domain.Page;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Where the free Sunday sessions are read from; the charging module supplies them.
public interface FreeChargingUsageSource {
    Page<FreeChargingUse> page(int page, int size);

    Map<UUID, FreeUseSummary> summariesOf(Collection<UUID> driverIds);

    List<FreeChargingUse> usesOf(UUID driverId);
}

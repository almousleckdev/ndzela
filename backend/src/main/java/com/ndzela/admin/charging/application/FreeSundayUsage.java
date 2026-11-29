package com.ndzela.admin.charging.application;

import com.ndzela.admin.charging.domain.FreeSundayUse;
import com.ndzela.admin.charging.domain.FreeSundayUseRepository;
import com.ndzela.admin.charging.domain.IdTag;
import com.ndzela.admin.charging.domain.IdTagRepository;
import com.ndzela.admin.charging.domain.IdTagStatus;
import com.ndzela.admin.driver.application.DriverArrearsService;
import com.ndzela.admin.driver.application.model.DriverRef;
import com.ndzela.admin.freecharging.application.FreeChargingUsageSource;
import com.ndzela.admin.freecharging.application.FreeChargingUse;
import com.ndzela.admin.freecharging.application.FreeUseSummary;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

// The free Sunday history: the sessions Zella fed as FREE_SUNDAY, with the NDZela driver the customer is linked to. The tenant filter keeps it to one country.
@Component
@RequiredArgsConstructor
public class FreeSundayUsage implements FreeChargingUsageSource {
    private final FreeSundayUseRepository uses;
    private final IdTagRepository tags;
    private final DriverArrearsService drivers;

    @Override
    @Transactional(readOnly = true)
    public Page<FreeChargingUse> page(int page, int size) {
        Page<FreeSundayUse> found = uses.newestFirst(PageRequest.of(page, size));
        Map<String, UUID> driverOf = driverOfCustomers(found.stream().map(FreeSundayUse::customerId).distinct().toList());
        Map<UUID, DriverRef> people = drivers.refs(driverOf.values());
        return found.map(use -> {
            UUID driverId = driverOf.get(use.customerId());
            return toUse(use, driverId == null ? null : people.get(driverId));
        });
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, FreeUseSummary> summariesOf(Collection<UUID> driverIds) {
        if (driverIds.isEmpty()) {
            return Map.of();
        }
        Map<String, UUID> driverOf = linkedCustomers(driverIds);
        Map<UUID, FreeUseSummary> summaries = new HashMap<>();
        uses.summariesOf(driverOf.keySet()).forEach(row -> summaries.merge(driverOf.get(row.getCustomerId()),
                new FreeUseSummary((int) row.getUses(), row.getLastStartedAt() == null ? null : row.getLastStartedAt().toInstant()),
                FreeSundayUsage::add));
        return summaries;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FreeChargingUse> usesOf(UUID driverId) {
        Map<String, UUID> driverOf = linkedCustomers(List.of(driverId));
        if (driverOf.isEmpty()) {
            return List.of();
        }
        DriverRef driver = drivers.refs(List.of(driverId)).get(driverId);
        return uses.ofCustomers(driverOf.keySet()).stream().map(use -> toUse(use, driver)).toList();
    }

    private Map<String, UUID> linkedCustomers(Collection<UUID> driverIds) {
        return tags.findAllByDriverIdInAndStatus(driverIds, IdTagStatus.LINKED).stream()
                .collect(Collectors.toMap(IdTag::getCustomerId, IdTag::getDriverId, (first, second) -> first));
    }

    private static FreeChargingUse toUse(FreeSundayUse use, DriverRef driver) {
        return new FreeChargingUse(use.sessionId(), driver == null ? null : driver.id(), driver == null ? null : driver.fullName(),
                use.startedAt() == null ? null : use.startedAt().toInstant(), use.energyWh() == null ? null : BigDecimal.valueOf(use.energyWh(), 3), use.stopReason());
    }

    private static FreeUseSummary add(FreeUseSummary one, FreeUseSummary other) {
        Instant last = one.lastUsedAt() == null || (other.lastUsedAt() != null && other.lastUsedAt().isAfter(one.lastUsedAt())) ? other.lastUsedAt() : one.lastUsedAt();
        return new FreeUseSummary(one.count() + other.count(), last);
    }

    private Map<String, UUID> driverOfCustomers(List<String> customerIds) {
        if (customerIds.isEmpty()) {
            return Map.of();
        }
        return tags.findAllByCustomerIdInAndStatus(customerIds, IdTagStatus.LINKED).stream()
                .collect(Collectors.toMap(IdTag::getCustomerId, IdTag::getDriverId, (first, second) -> first));
    }
}

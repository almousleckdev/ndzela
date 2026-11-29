package com.ndzela.admin.payment.application;

import com.ndzela.admin.contract.api.dto.ContractResponse;
import com.ndzela.admin.contract.application.ContractService;
import com.ndzela.admin.driver.application.RescheduledDrivers;
import com.ndzela.admin.payment.api.dto.RescheduledDayCountResponse;
import com.ndzela.admin.payment.domain.RescheduledDay;
import com.ndzela.admin.payment.domain.RescheduledDayRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

// Who has rent days pushed on the active contract. It needs only the stored days and the contracts, so the drivers list can use it.
@Service
@RequiredArgsConstructor
public class RescheduledDriversQuery implements RescheduledDrivers {
    private final RescheduledDayRepository rescheduled;
    private final ContractService contractService;

    @Override
    @Transactional(readOnly = true)
    public Set<UUID> ids() {
        return counts(rescheduled.findAll().stream().map(RescheduledDay::getDriverId).distinct().toList())
                .stream().map(RescheduledDayCountResponse::driverId).collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public List<RescheduledDayCountResponse> counts(Collection<UUID> driverIds) {
        Map<UUID, ContractResponse> active = contractService.activeOf(driverIds);
        return rescheduled.findAllByDriverIdIn(active.keySet()).stream()
                .filter(day -> day.getContractId().equals(active.get(day.getDriverId()).id()))
                .collect(Collectors.groupingBy(RescheduledDay::getDriverId, Collectors.summingInt(day -> 1)))
                .entrySet().stream().map(entry -> new RescheduledDayCountResponse(entry.getKey(), entry.getValue())).toList();
    }
}

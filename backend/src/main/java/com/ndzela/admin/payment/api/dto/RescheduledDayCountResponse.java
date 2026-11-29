package com.ndzela.admin.payment.api.dto;

import java.util.UUID;

public record RescheduledDayCountResponse(UUID driverId, int days) {
}

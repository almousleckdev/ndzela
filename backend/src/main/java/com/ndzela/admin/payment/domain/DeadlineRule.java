package com.ndzela.admin.payment.domain;

import java.time.LocalTime;

// When a day's rent is due: how many days after it, and at what time, in the contract's own time zone.
public record DeadlineRule(int dayOffset, LocalTime time) {
    public static final DeadlineRule GABON = new DeadlineRule(1, LocalTime.NOON);
    public static final DeadlineRule MALI_MOTO = new DeadlineRule(1, LocalTime.of(9, 0));
    public static final DeadlineRule MALI_CAR = new DeadlineRule(1, LocalTime.MIDNIGHT);
}

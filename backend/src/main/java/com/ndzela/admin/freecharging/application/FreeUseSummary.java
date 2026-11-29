package com.ndzela.admin.freecharging.application;

import java.time.Instant;

// How often a driver charged free, and when last
public record FreeUseSummary(int count, Instant lastUsedAt) {
    public static final FreeUseSummary NONE = new FreeUseSummary(0, null);
}

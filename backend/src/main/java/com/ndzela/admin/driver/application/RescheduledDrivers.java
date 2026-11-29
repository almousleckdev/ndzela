package com.ndzela.admin.driver.application;

import java.util.Set;
import java.util.UUID;

// Which drivers have rent days pushed to the end of their active contract. Implemented by payment, which already depends on drivers.
public interface RescheduledDrivers {
    Set<UUID> ids();
}

package com.ndzela.admin.infrastructure.pvit;

import java.math.BigDecimal;

// What PVit says about a transaction. `message` is PVit's own explanation of a FAILED status (the
// phone's network, an insufficient balance, a refusal, whatever PVit itself reports) - null when PVit
// gives none.
public record PvitTransaction(PvitStatus status, String merchantReference, BigDecimal amount, BigDecimal fees, String operatorCode, String message) {}

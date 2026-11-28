package com.ndzela.admin.infrastructure.pvit;

// PVit could not be reached or refused a call.
public class PvitException extends RuntimeException {
    private final boolean notFound;
    private final boolean nothingCharged;

    public PvitException(String message) {
        this(message, null, false);
    }

    public PvitException(String message, Throwable cause) {
        this(message, cause, false);
    }

    public PvitException(String message, Throwable cause, boolean notFound) {
        this(message, cause, notFound, false);
    }

    private PvitException(String message, Throwable cause, boolean notFound, boolean nothingCharged) {
        super(message, cause);
        this.notFound = notFound;
        this.nothingCharged = nothingCharged;
    }

    // PVit turned the payment down, or it never left this server: the customer cannot be debited for it.
    public static PvitException nothingCharged(String message) {
        return nothingCharged(message, null, false);
    }

    public static PvitException nothingCharged(String message, Throwable cause, boolean notFound) {
        return new PvitException(message, cause, notFound, true);
    }

    // False means the outcome of a payment is unknown: PVit may still debit the customer.
    public boolean isNothingCharged() {
        return nothingCharged;
    }

    // PVit answered that it has no such transaction, as opposed to being unreachable or failing.
    public boolean isNotFound() {
        return notFound;
    }
}

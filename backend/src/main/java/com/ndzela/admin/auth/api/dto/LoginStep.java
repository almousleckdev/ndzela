package com.ndzela.admin.auth.api.dto;

public enum LoginStep {
    EMAIL_OTP,
    MFA_SETUP,
    MFA_VERIFY,
    PASSWORD_CHANGE_REQUIRED
}

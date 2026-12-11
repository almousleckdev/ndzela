package com.ndzela.admin.auth.api.dto;

import com.ndzela.admin.common.validation.StrongPassword;

import jakarta.validation.constraints.NotBlank;

public record PasswordChangeRequest(
        @NotBlank(message = "Challenge token is required") String challengeToken,
        @StrongPassword String newPassword
) {}

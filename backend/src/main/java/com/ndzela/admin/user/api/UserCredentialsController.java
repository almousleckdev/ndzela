package com.ndzela.admin.user.api;

import com.ndzela.admin.user.api.dto.TemporaryPasswordRequest;
import com.ndzela.admin.user.application.UserCredentialsService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserCredentialsController {
    private final UserCredentialsService credentials;

    @PostMapping("/{id}/password-reset")
    @PreAuthorize("hasAuthority('users:credentials')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setTemporaryPassword(@PathVariable UUID id, @Valid @RequestBody TemporaryPasswordRequest request) {
        credentials.setTemporaryPassword(id, request.password());
    }
}

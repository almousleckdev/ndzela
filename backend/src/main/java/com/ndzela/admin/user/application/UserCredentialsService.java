package com.ndzela.admin.user.application;

import com.ndzela.admin.audit.application.AuditService;
import com.ndzela.admin.auth.application.RefreshTokenService;
import com.ndzela.admin.common.exception.ResourceNotFoundException;
import com.ndzela.admin.security.OpaqueTokens;
import com.ndzela.admin.user.domain.User;
import com.ndzela.admin.user.domain.UserRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

// Helping a staff member who lost their login: a temporary password. The password itself is never audited, logged or returned.
@Service
@RequiredArgsConstructor
public class UserCredentialsService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokens;
    private final AuditService audit;

    @Transactional
    public void setTemporaryPassword(UUID id, String password) {
        User user = userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found."));
        user.setPassword(passwordEncoder.encode(password));
        user.setMustChangePassword(true);
        user.setSessionId(OpaqueTokens.generate());
        userRepository.save(user);
        refreshTokens.revokeAll(user.getEmail());
        audit.record("STAFF_PASSWORD_RESET", "USER", user.getId().toString(), displayName(user), user.countryIdOrNull(), "temporary password set by an administrator");
    }

    private static String displayName(User user) {
        String name = ((user.getFirstName() == null ? "" : user.getFirstName()) + " " + (user.getLastName() == null ? "" : user.getLastName())).trim();
        return name.isEmpty() ? user.getEmail() : name;
    }
}

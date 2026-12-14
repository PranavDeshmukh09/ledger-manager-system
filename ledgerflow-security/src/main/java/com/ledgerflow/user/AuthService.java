package com.ledgerflow.user;

import com.ledgerflow.common.exception.DomainException;
import com.ledgerflow.common.exception.TenantAccessDeniedException;
import com.ledgerflow.security.JwtService;
import com.ledgerflow.tenant.Tenant;
import com.ledgerflow.tenant.TenantRepository;
import com.ledgerflow.tenant.TenantStatus;
import com.ledgerflow.user.dto.AuthResponse;
import com.ledgerflow.user.dto.LoginRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedSlug = request.tenantSlug().trim().toLowerCase(Locale.ROOT);
        Tenant tenant = tenantRepository.findBySlug(normalizedSlug)
                .orElseThrow(this::invalidCredentials);

        if (tenant.getStatus() != TenantStatus.ACTIVE) {
            throw new TenantAccessDeniedException("Tenant is suspended.");
        }

        User user = userRepository.findByTenantIdAndEmailIgnoreCase(tenant.getId(), request.email().trim())
                .orElseThrow(this::invalidCredentials);

        if (!user.isActive() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw invalidCredentials();
        }

        String token = jwtService.generateToken(
                user.getId(),
                tenant.getId(),
                user.getEmail(),
                user.getRole()
        );

        return new AuthResponse(
                token,
                "Bearer",
                jwtService.getExpirationMs(),
                tenant.getId(),
                user.getId(),
                null,
                user.getRole()
        );
    }

    private DomainException invalidCredentials() {
        return new DomainException(
                HttpStatus.UNAUTHORIZED,
                "invalid_credentials",
                "Invalid tenant slug, email, or password."
        );
    }
}

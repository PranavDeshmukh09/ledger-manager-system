package com.ledgerflow.tenant;

import com.ledgerflow.common.exception.ConflictException;
import com.ledgerflow.common.port.AccountProvisioningPort;
import com.ledgerflow.security.JwtService;
import com.ledgerflow.tenant.dto.RegisterTenantRequest;
import com.ledgerflow.user.Role;
import com.ledgerflow.user.User;
import com.ledgerflow.user.UserRepository;
import com.ledgerflow.user.dto.AuthResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TenantOnboardingService {

    private static final BigDecimal DEFAULT_AUTO_APPROVAL_LIMIT = new BigDecimal("5000.0000");

    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccountProvisioningPort accountProvisioningPort;
    private final JwtService jwtService;

    @Transactional
    public AuthResponse registerTenant(RegisterTenantRequest request) {
        String normalizedSlug = request.slug().trim().toLowerCase(Locale.ROOT);
        if (tenantRepository.existsBySlug(normalizedSlug)) {
            throw new ConflictException("Tenant slug already exists: " + normalizedSlug);
        }

        String currency = request.currency().trim().toUpperCase(Locale.ROOT);
        BigDecimal autoLimit = request.autoApprovalLimit() != null
                ? request.autoApprovalLimit().setScale(4, RoundingMode.HALF_EVEN)
                : DEFAULT_AUTO_APPROVAL_LIMIT;

        Tenant tenant = new Tenant();
        tenant.setName(request.tenantName().trim());
        tenant.setSlug(normalizedSlug);
        tenant.setDefaultCurrency(currency);
        tenant.setAutoApprovalLimit(autoLimit);
        tenant.setStatus(TenantStatus.ACTIVE);
        Tenant savedTenant = tenantRepository.save(tenant);

        User adminUser = new User();
        adminUser.setTenantId(savedTenant.getId());
        adminUser.setEmail(request.adminEmail().trim().toLowerCase(Locale.ROOT));
        adminUser.setFullName(request.adminFullName().trim());
        adminUser.setPasswordHash(passwordEncoder.encode(request.password()));
        adminUser.setRole(Role.ADMIN);
        adminUser.setActive(true);
        User savedAdmin = userRepository.save(adminUser);

        UUID treasuryAccountId = accountProvisioningPort.createTreasuryAccount(
                savedTenant.getId(),
                currency
        );

        String token = jwtService.generateToken(
                savedAdmin.getId(),
                savedTenant.getId(),
                savedAdmin.getEmail(),
                savedAdmin.getRole()
        );

        return new AuthResponse(
                token,
                "Bearer",
                jwtService.getExpirationMs(),
                savedTenant.getId(),
                savedAdmin.getId(),
                treasuryAccountId,
                savedAdmin.getRole()
        );
    }
}

package com.ledgerflow.tenant;

import com.ledgerflow.common.exception.ConflictException;
import com.ledgerflow.common.port.AccountProvisioningPort;
import com.ledgerflow.security.JwtProperties;
import com.ledgerflow.security.JwtService;
import com.ledgerflow.tenant.dto.RegisterTenantRequest;
import com.ledgerflow.user.Role;
import com.ledgerflow.user.User;
import com.ledgerflow.user.UserRepository;
import com.ledgerflow.user.dto.AuthResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TenantOnboardingServiceTest {

    @Mock
    private TenantRepository tenantRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AccountProvisioningPort accountProvisioningPort;

    private TenantOnboardingService service;

    @BeforeEach
    void setUp() {
        JwtProperties props = new JwtProperties();
        props.setSecret("ledgerflow-test-signing-key-with-more-than-256-bits-of-entropy");
        props.setExpirationMs(3600000L);
        JwtService jwtService = new JwtService(props);
        PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        service = new TenantOnboardingService(
                tenantRepository,
                userRepository,
                passwordEncoder,
                accountProvisioningPort,
                jwtService
        );
    }

    @Test
    void registersTenantAdminAndTreasuryAccount() {
        UUID tenantId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID treasuryId = UUID.randomUUID();

        when(tenantRepository.existsBySlug("northwind-fin")).thenReturn(false);
        when(tenantRepository.save(any(Tenant.class))).thenAnswer(inv -> {
            Tenant t = inv.getArgument(0);
            t.setId(tenantId);
            return t;
        });
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(userId);
            return u;
        });
        when(accountProvisioningPort.createTreasuryAccount(tenantId, "USD")).thenReturn(treasuryId);

        RegisterTenantRequest request = new RegisterTenantRequest(
                "Northwind Financial",
                "northwind-fin",
                "USD",
                "Priya Nair",
                "priya@northwind.test",
                "StrongPass123!",
                new BigDecimal("2500.00")
        );

        AuthResponse response = service.registerTenant(request);

        assertThat(response.tenantId()).isEqualTo(tenantId);
        assertThat(response.userId()).isEqualTo(userId);
        assertThat(response.treasuryAccountId()).isEqualTo(treasuryId);
        assertThat(response.role()).isEqualTo(Role.ADMIN);
        assertThat(response.accessToken()).isNotBlank();
        verify(accountProvisioningPort).createTreasuryAccount(tenantId, "USD");
    }

    @Test
    void rejectsDuplicateTenantSlug() {
        when(tenantRepository.existsBySlug("northwind-fin")).thenReturn(true);

        RegisterTenantRequest request = new RegisterTenantRequest(
                "Northwind Financial",
                "northwind-fin",
                "INR",
                "Priya Nair",
                "priya@northwind.test",
                "StrongPass123!",
                null
        );

        assertThatThrownBy(() -> service.registerTenant(request))
                .isInstanceOf(ConflictException.class);
    }
}

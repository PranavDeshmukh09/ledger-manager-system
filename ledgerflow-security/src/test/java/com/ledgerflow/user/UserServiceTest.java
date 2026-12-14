package com.ledgerflow.user;

import com.ledgerflow.common.exception.ResourceNotFoundException;
import com.ledgerflow.common.port.AccountProvisioningPort;
import com.ledgerflow.tenant.Tenant;
import com.ledgerflow.tenant.TenantContext;
import com.ledgerflow.tenant.TenantRepository;
import com.ledgerflow.user.dto.CreateUserRequest;
import com.ledgerflow.user.dto.UserResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private TenantRepository tenantRepository;

    @Mock
    private AccountProvisioningPort accountProvisioningPort;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(
                userRepository,
                tenantRepository,
                new BCryptPasswordEncoder(),
                accountProvisioningPort
        );
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void createsUserAndProvisionsWalletInsideCurrentTenant() {
        UUID tenantId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        TenantContext.setTenantId(tenantId);

        Tenant tenant = new Tenant();
        tenant.setId(tenantId);
        tenant.setDefaultCurrency("INR");

        when(userRepository.existsByTenantIdAndEmailIgnoreCase(tenantId, "arjun@northwind.test")).thenReturn(false);
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(userId);
            return u;
        });
        when(accountProvisioningPort.createPersonalWallet(tenantId, userId, "Arjun Mehta", "INR"))
                .thenReturn(walletId);

        UserResponse response = userService.createUser(
                new CreateUserRequest("arjun@northwind.test", "Arjun Mehta", "Password123!", Role.MEMBER)
        );

        assertThat(response.id()).isEqualTo(userId);
        assertThat(response.tenantId()).isEqualTo(tenantId);
        assertThat(response.walletAccountId()).isEqualTo(walletId);
        assertThat(response.role()).isEqualTo(Role.MEMBER);
        verify(accountProvisioningPort).createPersonalWallet(tenantId, userId, "Arjun Mehta", "INR");
    }

    @Test
    void blocksCrossTenantUserLookup() {
        UUID tenantA = UUID.randomUUID();
        UUID userInTenantB = UUID.randomUUID();
        TenantContext.setTenantId(tenantA);

        when(userRepository.findByIdAndTenantId(userInTenantB, tenantA)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUser(userInTenantB))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}

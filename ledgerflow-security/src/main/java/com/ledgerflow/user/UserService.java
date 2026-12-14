package com.ledgerflow.user;

import com.ledgerflow.common.exception.ConflictException;
import com.ledgerflow.common.exception.ResourceNotFoundException;
import com.ledgerflow.common.port.AccountProvisioningPort;
import com.ledgerflow.tenant.Tenant;
import com.ledgerflow.tenant.TenantContext;
import com.ledgerflow.tenant.TenantRepository;
import com.ledgerflow.user.dto.CreateUserRequest;
import com.ledgerflow.user.dto.UserResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccountProvisioningPort accountProvisioningPort;

    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByTenantIdAndEmailIgnoreCase(tenantId, normalizedEmail)) {
            throw new ConflictException("User email already exists in this tenant: " + normalizedEmail);
        }

        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found."));

        User user = new User();
        user.setTenantId(tenantId);
        user.setEmail(normalizedEmail);
        user.setFullName(request.fullName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(request.role());
        user.setActive(true);
        User saved = userRepository.save(user);

        UUID walletAccountId = accountProvisioningPort.createPersonalWallet(
                tenantId,
                saved.getId(),
                saved.getFullName(),
                tenant.getDefaultCurrency()
        );

        return UserResponse.from(saved, walletAccountId);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listUsers() {
        UUID tenantId = TenantContext.requireTenantId();
        return userRepository.findAllByTenantIdOrderByCreatedAtDesc(tenantId).stream()
                .map(user -> UserResponse.from(user, null))
                .toList();
    }

    @Transactional(readOnly = true)
    public UserResponse getUser(UUID userId) {
        UUID tenantId = TenantContext.requireTenantId();
        User user = userRepository.findByIdAndTenantId(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return UserResponse.from(user, null);
    }
}

package com.ledgerflow.user;

import com.ledgerflow.common.web.ApiResponse;
import com.ledgerflow.tenant.TenantOnboardingService;
import com.ledgerflow.tenant.dto.RegisterTenantRequest;
import com.ledgerflow.user.dto.AuthResponse;
import com.ledgerflow.user.dto.LoginRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final TenantOnboardingService tenantOnboardingService;
    private final AuthService authService;

    @PostMapping("/register-tenant")
    public ResponseEntity<ApiResponse<AuthResponse>> registerTenant(
            @Valid @RequestBody RegisterTenantRequest request
    ) {
        AuthResponse response = tenantOnboardingService.registerTenant(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @Valid @RequestBody LoginRequest request
    ) {
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(ApiResponse.ok(response));
    }
}

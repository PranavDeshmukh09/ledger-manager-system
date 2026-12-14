package com.ledgerflow.user;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ledgerflow.common.exception.GlobalExceptionHandler;
import com.ledgerflow.security.JwtAuthenticationFilter;
import com.ledgerflow.security.JwtService;
import com.ledgerflow.security.SecurityConfig;
import com.ledgerflow.security.SecurityExceptionHandler;
import com.ledgerflow.tenant.TenantContext;
import com.ledgerflow.user.dto.CreateUserRequest;
import com.ledgerflow.user.dto.UserResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = UserController.class)
@Import({
        UserController.class,
        SecurityConfig.class,
        SecurityExceptionHandler.class,
        JwtAuthenticationFilter.class,
        JwtService.class,
        GlobalExceptionHandler.class
})
@TestPropertySource(properties = {
        "ledgerflow.security.jwt.secret=ledgerflow-test-signing-key-with-more-than-256-bits-of-entropy",
        "ledgerflow.security.jwt.expiration-ms=3600000"
})
class UserControllerSecurityTest {

    @SpringBootConfiguration
    static class TestApplication {
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private UserService userService;

    @Test
    void rejectsUnauthenticatedRequestWith401() throws Exception {
        CreateUserRequest request = new CreateUserRequest(
                "member@northwind.test",
                "Rohan Rao",
                "Password123!",
                Role.MEMBER
        );

        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("unauthorized"));
    }

    @Test
    void rejectsMemberRoleWith403() throws Exception {
        String memberToken = jwtService.generateToken(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "member@northwind.test",
                Role.MEMBER
        );
        CreateUserRequest request = new CreateUserRequest(
                "other@northwind.test",
                "Kiran Shah",
                "Password123!",
                Role.MEMBER
        );

        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("access_denied"));

        assertThat(TenantContext.getTenantId()).isNull();
    }

    @Test
    void allowsAdminRoleAndClearsTenantContextAfterRequest() throws Exception {
        UUID tenantId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        String adminToken = jwtService.generateToken(
                UUID.randomUUID(),
                tenantId,
                "admin@northwind.test",
                Role.ADMIN
        );
        CreateUserRequest request = new CreateUserRequest(
                "manager@northwind.test",
                "Meera Joshi",
                "Password123!",
                Role.MANAGER
        );

        when(userService.createUser(any(CreateUserRequest.class)))
                .thenReturn(new UserResponse(userId, tenantId, "manager@northwind.test", "Meera Joshi", Role.MANAGER, true, walletId));

        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.tenantId").value(tenantId.toString()))
                .andExpect(jsonPath("$.data.walletAccountId").value(walletId.toString()));

        assertThat(TenantContext.getTenantId()).isNull();
    }
}

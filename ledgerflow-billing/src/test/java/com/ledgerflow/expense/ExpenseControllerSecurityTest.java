package com.ledgerflow.expense;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ledgerflow.common.exception.GlobalExceptionHandler;
import com.ledgerflow.expense.dto.ExpenseResponse;
import com.ledgerflow.expense.dto.ExpenseReviewRequest;
import com.ledgerflow.security.JwtAuthenticationFilter;
import com.ledgerflow.security.JwtService;
import com.ledgerflow.security.SecurityConfig;
import com.ledgerflow.security.SecurityExceptionHandler;
import com.ledgerflow.user.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ExpenseController.class)
@Import({
        ExpenseController.class,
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
class ExpenseControllerSecurityTest {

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
    private ExpenseService expenseService;

    @Test
    void rejectsMemberAttemptingExpenseReview() throws Exception {
        String memberToken = jwtService.generateToken(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "member@northwind.test",
                Role.MEMBER
        );

        mockMvc.perform(post("/api/v1/expenses/" + UUID.randomUUID() + "/review")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ExpenseReviewRequest(ReviewDecision.APPROVE, null)
                        )))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("access_denied"));
    }

    @Test
    void allowsManagerToReviewExpense() throws Exception {
        UUID tenantId = UUID.randomUUID();
        UUID managerId = UUID.randomUUID();
        UUID expenseId = UUID.randomUUID();
        String managerToken = jwtService.generateToken(
                managerId,
                tenantId,
                "manager@northwind.test",
                Role.MANAGER
        );

        ExpenseResponse response = new ExpenseResponse(
                expenseId,
                tenantId,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                new BigDecimal("6500.0000"),
                "USD",
                "TRAVEL",
                "Conference",
                ExpenseStatus.SETTLED,
                managerId,
                null,
                UUID.randomUUID(),
                Instant.now(),
                Instant.now()
        );

        when(expenseService.reviewExpense(eq(managerId), eq(expenseId), any(ExpenseReviewRequest.class)))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/expenses/" + expenseId + "/review")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ExpenseReviewRequest(ReviewDecision.APPROVE, null)
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SETTLED"));
    }
}

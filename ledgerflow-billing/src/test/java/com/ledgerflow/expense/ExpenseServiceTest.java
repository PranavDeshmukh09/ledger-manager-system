package com.ledgerflow.expense;

import com.ledgerflow.common.event.BudgetThresholdExceededEvent;
import com.ledgerflow.common.event.ExpenseReviewedEvent;
import com.ledgerflow.common.exception.DomainException;
import com.ledgerflow.expense.dto.ExpenseResponse;
import com.ledgerflow.expense.dto.ExpenseReviewRequest;
import com.ledgerflow.expense.dto.SubmitExpenseRequest;
import com.ledgerflow.ledger.Account;
import com.ledgerflow.ledger.AccountRepository;
import com.ledgerflow.ledger.AccountStatus;
import com.ledgerflow.ledger.AccountType;
import com.ledgerflow.ledger.LedgerService;
import com.ledgerflow.ledger.dto.TransactionResponse;
import com.ledgerflow.tenant.Tenant;
import com.ledgerflow.tenant.TenantContext;
import com.ledgerflow.tenant.TenantRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private TenantRepository tenantRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private LedgerService ledgerService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private ExpenseService expenseService;

    private UUID tenantId;
    private UUID userId;
    private UUID sourceAccountId;
    private UUID clearingAccountId;

    @BeforeEach
    void setUp() {
        expenseService = new ExpenseService(
                expenseRepository,
                tenantRepository,
                accountRepository,
                ledgerService,
                eventPublisher
        );
        tenantId = UUID.randomUUID();
        userId = UUID.randomUUID();
        sourceAccountId = UUID.randomUUID();
        clearingAccountId = UUID.randomUUID();
        TenantContext.setTenantId(tenantId);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void autoApprovesAndSettlesExpenseBelowLimit() {
        Tenant tenant = tenant("5000.0000");
        Account source = account(sourceAccountId, AccountType.DEPARTMENT_BUDGET, "10000.0000", null);
        Account clearing = account(clearingAccountId, AccountType.VENDOR_CLEARING, "0.0000", null);
        UUID txGroupId = UUID.randomUUID();

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(accountRepository.findByIdAndTenantId(sourceAccountId, tenantId)).thenReturn(Optional.of(source));
        when(accountRepository.findByIdAndTenantId(clearingAccountId, tenantId)).thenReturn(Optional.of(clearing));
        when(expenseRepository.save(any(Expense.class))).thenAnswer(inv -> {
            Expense e = inv.getArgument(0);
            if (e.getId() == null) {
                e.setId(UUID.randomUUID());
            }
            return e;
        });
        when(ledgerService.executeInternalTransfer(
                eq(tenantId), eq(sourceAccountId), eq(clearingAccountId),
                eq(new BigDecimal("1200.0000")), eq("USD"), anyString(), eq("Cloud hosting")
        )).thenReturn(txResponse(txGroupId, "1200.0000"));

        ExpenseResponse response = expenseService.submitExpense(userId, new SubmitExpenseRequest(
                sourceAccountId, clearingAccountId, new BigDecimal("1200.00"), "USD", "INFRA", "Cloud hosting"
        ));

        assertThat(response.status()).isEqualTo(ExpenseStatus.SETTLED);
        assertThat(response.transactionGroupId()).isEqualTo(txGroupId);
    }

    @Test
    void holdsExpenseAboveAutoApprovalLimitAsPending() {
        Tenant tenant = tenant("5000.0000");
        Account source = account(sourceAccountId, AccountType.DEPARTMENT_BUDGET, "20000.0000", null);
        Account clearing = account(clearingAccountId, AccountType.VENDOR_CLEARING, "0.0000", null);

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(accountRepository.findByIdAndTenantId(sourceAccountId, tenantId)).thenReturn(Optional.of(source));
        when(accountRepository.findByIdAndTenantId(clearingAccountId, tenantId)).thenReturn(Optional.of(clearing));
        when(expenseRepository.save(any(Expense.class))).thenAnswer(inv -> {
            Expense e = inv.getArgument(0);
            e.setId(UUID.randomUUID());
            return e;
        });

        ExpenseResponse response = expenseService.submitExpense(userId, new SubmitExpenseRequest(
                sourceAccountId, clearingAccountId, new BigDecimal("7500.00"), "USD", "HARDWARE", "Workstations"
        ));

        assertThat(response.status()).isEqualTo(ExpenseStatus.PENDING_APPROVAL);
        assertThat(response.transactionGroupId()).isNull();
        verify(ledgerService, never()).executeInternalTransfer(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void publishesBudgetThresholdEventAtEightyPercentAndBlocksAboveHundredPercent() {
        Tenant tenant = tenant("5000.0000");
        Account source = account(sourceAccountId, AccountType.DEPARTMENT_BUDGET, "10000.0000", new BigDecimal("1000.0000"));
        Account clearing = account(clearingAccountId, AccountType.VENDOR_CLEARING, "0.0000", null);

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(accountRepository.findByIdAndTenantId(sourceAccountId, tenantId)).thenReturn(Optional.of(source));
        when(accountRepository.findByIdAndTenantId(clearingAccountId, tenantId)).thenReturn(Optional.of(clearing));
        when(expenseRepository.save(any(Expense.class))).thenAnswer(inv -> {
            Expense e = inv.getArgument(0);
            if (e.getId() == null) {
                e.setId(UUID.randomUUID());
            }
            return e;
        });
        when(expenseRepository.sumSpendSince(eq(tenantId), eq(sourceAccountId), anyCollection(), any(Instant.class)))
                .thenReturn(new BigDecimal("600.0000"));
        when(ledgerService.executeInternalTransfer(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(txResponse(UUID.randomUUID(), "250.0000"));

        expenseService.submitExpense(userId, new SubmitExpenseRequest(
                sourceAccountId, clearingAccountId, new BigDecimal("250.00"), "USD", "TRAVEL", "Flight"
        ));

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue()).isInstanceOf(BudgetThresholdExceededEvent.class);
        BudgetThresholdExceededEvent alert = (BudgetThresholdExceededEvent) eventCaptor.getValue();
        assertThat(alert.thresholdPercent()).isEqualTo(80);

        when(expenseRepository.sumSpendSince(eq(tenantId), eq(sourceAccountId), anyCollection(), any(Instant.class)))
                .thenReturn(new BigDecimal("850.0000"));

        assertThatThrownBy(() -> expenseService.submitExpense(userId, new SubmitExpenseRequest(
                sourceAccountId, clearingAccountId, new BigDecimal("200.00"), "USD", "TRAVEL", "Hotel"
        ))).isInstanceOf(DomainException.class);
    }

    @Test
    void approvesPendingExpenseAndPublishesReviewedEvent() {
        UUID expenseId = UUID.randomUUID();
        UUID reviewerId = UUID.randomUUID();
        UUID txGroupId = UUID.randomUUID();

        Expense pending = new Expense();
        pending.setId(expenseId);
        pending.setTenantId(tenantId);
        pending.setSubmittedByUserId(userId);
        pending.setSourceAccountId(sourceAccountId);
        pending.setClearingAccountId(clearingAccountId);
        pending.setAmount(new BigDecimal("6000.0000"));
        pending.setCurrency("USD");
        pending.setCategory("SECURITY");
        pending.setDescription("Audit engagement");
        pending.setStatus(ExpenseStatus.PENDING_APPROVAL);

        Account source = account(sourceAccountId, AccountType.DEPARTMENT_BUDGET, "20000.0000", null);

        when(expenseRepository.findByIdAndTenantId(expenseId, tenantId)).thenReturn(Optional.of(pending));
        when(accountRepository.findByIdAndTenantId(sourceAccountId, tenantId)).thenReturn(Optional.of(source));
        when(ledgerService.executeInternalTransfer(
                tenantId, sourceAccountId, clearingAccountId,
                new BigDecimal("6000.0000"), "USD", "EXP-" + expenseId, "Audit engagement"
        )).thenReturn(txResponse(txGroupId, "6000.0000"));
        when(expenseRepository.save(any(Expense.class))).thenAnswer(inv -> inv.getArgument(0));

        ExpenseResponse response = expenseService.reviewExpense(
                reviewerId,
                expenseId,
                new ExpenseReviewRequest(ReviewDecision.APPROVE, null)
        );

        assertThat(response.status()).isEqualTo(ExpenseStatus.SETTLED);
        assertThat(response.reviewedByUserId()).isEqualTo(reviewerId);
        verify(eventPublisher).publishEvent(any(ExpenseReviewedEvent.class));
    }

    private Tenant tenant(String autoLimit) {
        Tenant t = new Tenant();
        t.setId(tenantId);
        t.setAutoApprovalLimit(new BigDecimal(autoLimit));
        return t;
    }

    private Account account(UUID id, AccountType type, String balance, BigDecimal monthlyCap) {
        Account a = new Account();
        a.setId(id);
        a.setTenantId(tenantId);
        a.setAccountType(type);
        a.setCurrency("USD");
        a.setBalance(new BigDecimal(balance));
        a.setMonthlySpendCap(monthlyCap);
        a.setStatus(AccountStatus.ACTIVE);
        return a;
    }

    private TransactionResponse txResponse(UUID groupId, String amount) {
        return new TransactionResponse(
                groupId,
                tenantId,
                sourceAccountId,
                clearingAccountId,
                new BigDecimal(amount),
                "USD",
                new BigDecimal("5000.0000"),
                new BigDecimal(amount),
                "EXP",
                Instant.now()
        );
    }
}

package com.ledgerflow.expense;

import com.ledgerflow.common.event.BudgetThresholdExceededEvent;
import com.ledgerflow.common.event.ExpenseReviewedEvent;
import com.ledgerflow.common.exception.DomainException;
import com.ledgerflow.common.exception.ResourceNotFoundException;
import com.ledgerflow.expense.dto.ExpenseResponse;
import com.ledgerflow.expense.dto.ExpenseReviewRequest;
import com.ledgerflow.expense.dto.SubmitExpenseRequest;
import com.ledgerflow.ledger.Account;
import com.ledgerflow.ledger.AccountRepository;
import com.ledgerflow.ledger.AccountStatus;
import com.ledgerflow.ledger.LedgerService;
import com.ledgerflow.ledger.MoneyUtils;
import com.ledgerflow.ledger.dto.TransactionResponse;
import com.ledgerflow.tenant.Tenant;
import com.ledgerflow.tenant.TenantContext;
import com.ledgerflow.tenant.TenantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ExpenseService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal WARNING_THRESHOLD_PCT = new BigDecimal("80.0000");
    private static final EnumSet<ExpenseStatus> COMMITTED_STATUSES =
            EnumSet.of(ExpenseStatus.APPROVED, ExpenseStatus.SETTLED);

    private final ExpenseRepository expenseRepository;
    private final TenantRepository tenantRepository;
    private final AccountRepository accountRepository;
    private final LedgerService ledgerService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public ExpenseResponse submitExpense(UUID submitterUserId, SubmitExpenseRequest request) {
        UUID tenantId = TenantContext.requireTenantId();

        BigDecimal amount = MoneyUtils.normalizePositiveAmount(request.amount());
        String currency = MoneyUtils.normalizeCurrency(request.currency());

        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found."));
        Account sourceAccount = accountRepository.findByIdAndTenantId(request.sourceAccountId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Source account not found."));
        Account clearingAccount = accountRepository.findByIdAndTenantId(request.clearingAccountId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Clearing account not found."));

        validateAccount(sourceAccount, currency, "Source");
        validateAccount(clearingAccount, currency, "Clearing");

        Expense expense = new Expense();
        expense.setTenantId(tenantId);
        expense.setSubmittedByUserId(submitterUserId);
        expense.setSourceAccountId(sourceAccount.getId());
        expense.setClearingAccountId(clearingAccount.getId());
        expense.setAmount(amount);
        expense.setCurrency(currency);
        expense.setCategory(request.category().trim());
        expense.setDescription(request.description().trim());
        expense.setStatus(ExpenseStatus.PENDING_APPROVAL);
        Expense saved = expenseRepository.save(expense);

        if (amount.compareTo(tenant.getAutoApprovalLimit()) <= 0) {
            enforceSpendCapAndNotify(tenantId, sourceAccount, saved);
            TransactionResponse tx = ledgerService.executeInternalTransfer(
                    tenantId,
                    sourceAccount.getId(),
                    clearingAccount.getId(),
                    amount,
                    currency,
                    "EXP-" + saved.getId(),
                    saved.getDescription()
            );
            saved.setStatus(ExpenseStatus.SETTLED);
            saved.setReviewedAt(Instant.now());
            saved.setTransactionGroupId(tx.transactionGroupId());
            return ExpenseResponse.from(expenseRepository.save(saved));
        }

        return ExpenseResponse.from(saved);
    }

    @Transactional
    public ExpenseResponse reviewExpense(UUID reviewerUserId, UUID expenseId, ExpenseReviewRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        Expense expense = expenseRepository.findByIdAndTenantId(expenseId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found."));

        if (expense.getStatus() != ExpenseStatus.PENDING_APPROVAL) {
            throw new DomainException(
                    HttpStatus.CONFLICT,
                    "invalid_expense_state",
                    "Only pending expenses can be reviewed."
            );
        }

        Instant now = Instant.now();
        if (request.decision() == ReviewDecision.REJECT) {
            if (!StringUtils.hasText(request.reason())) {
                throw new DomainException(
                        HttpStatus.BAD_REQUEST,
                        "rejection_reason_required",
                        "Rejection reason is required when rejecting an expense."
                );
            }
            expense.setStatus(ExpenseStatus.REJECTED);
            expense.setReviewedByUserId(reviewerUserId);
            expense.setRejectionReason(request.reason().trim());
            expense.setReviewedAt(now);
            Expense saved = expenseRepository.save(expense);

            eventPublisher.publishEvent(new ExpenseReviewedEvent(
                    tenantId,
                    saved.getId(),
                    reviewerUserId,
                    ReviewDecision.REJECT.name(),
                    saved.getAmount(),
                    saved.getCurrency(),
                    null,
                    saved.getRejectionReason(),
                    now
            ));
            return ExpenseResponse.from(saved);
        }

        Account sourceAccount = accountRepository.findByIdAndTenantId(expense.getSourceAccountId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Source account not found."));
        enforceSpendCapAndNotify(tenantId, sourceAccount, expense);

        TransactionResponse tx = ledgerService.executeInternalTransfer(
                tenantId,
                expense.getSourceAccountId(),
                expense.getClearingAccountId(),
                expense.getAmount(),
                expense.getCurrency(),
                "EXP-" + expense.getId(),
                expense.getDescription()
        );

        expense.setStatus(ExpenseStatus.SETTLED);
        expense.setReviewedByUserId(reviewerUserId);
        expense.setReviewedAt(now);
        expense.setTransactionGroupId(tx.transactionGroupId());
        Expense saved = expenseRepository.save(expense);

        eventPublisher.publishEvent(new ExpenseReviewedEvent(
                tenantId,
                saved.getId(),
                reviewerUserId,
                ReviewDecision.APPROVE.name(),
                saved.getAmount(),
                saved.getCurrency(),
                tx.transactionGroupId(),
                null,
                now
        ));
        return ExpenseResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public Page<ExpenseResponse> listExpenses(Pageable pageable) {
        UUID tenantId = TenantContext.requireTenantId();
        return expenseRepository.findAllByTenantIdOrderByCreatedAtDesc(tenantId, pageable)
                .map(ExpenseResponse::from);
    }

    @Transactional(readOnly = true)
    public ExpenseResponse getExpense(UUID expenseId) {
        UUID tenantId = TenantContext.requireTenantId();
        Expense expense = expenseRepository.findByIdAndTenantId(expenseId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found."));
        return ExpenseResponse.from(expense);
    }

    private void enforceSpendCapAndNotify(UUID tenantId, Account sourceAccount, Expense expense) {
        BigDecimal cap = sourceAccount.getMonthlySpendCap();
        if (cap == null) {
            return;
        }

        Instant monthStart = ZonedDateTime.now(ZoneOffset.UTC)
                .withDayOfMonth(1)
                .truncatedTo(ChronoUnit.DAYS)
                .toInstant();
        BigDecimal existingSpend = MoneyUtils.scale(expenseRepository.sumSpendSince(
                tenantId,
                sourceAccount.getId(),
                COMMITTED_STATUSES,
                monthStart
        ));
        BigDecimal projectedSpend = existingSpend.add(expense.getAmount());

        if (projectedSpend.compareTo(cap) > 0) {
            throw new DomainException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "monthly_spend_cap_exceeded",
                    "Expense exceeds the account monthly spend cap."
            );
        }

        BigDecimal utilizationPct = projectedSpend.multiply(HUNDRED)
                .divide(cap, MoneyUtils.INTERNAL_SCALE, RoundingMode.HALF_EVEN);

        if (projectedSpend.compareTo(cap) == 0) {
            eventPublisher.publishEvent(new BudgetThresholdExceededEvent(
                    tenantId,
                    sourceAccount.getId(),
                    expense.getId(),
                    cap,
                    projectedSpend,
                    100,
                    Instant.now()
            ));
        } else if (utilizationPct.compareTo(WARNING_THRESHOLD_PCT) >= 0) {
            eventPublisher.publishEvent(new BudgetThresholdExceededEvent(
                    tenantId,
                    sourceAccount.getId(),
                    expense.getId(),
                    cap,
                    projectedSpend,
                    80,
                    Instant.now()
            ));
        }
    }

    private void validateAccount(Account account, String currency, String label) {
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new DomainException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "account_inactive",
                    label + " account is not active."
            );
        }
        if (!account.getCurrency().equalsIgnoreCase(currency)) {
            throw new DomainException(
                    HttpStatus.BAD_REQUEST,
                    "currency_mismatch",
                    label + " account currency does not match expense currency."
            );
        }
    }
}

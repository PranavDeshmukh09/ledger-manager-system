package com.ledgerflow.expense.dto;

import com.ledgerflow.expense.Expense;
import com.ledgerflow.expense.ExpenseStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ExpenseResponse(
        UUID id,
        UUID tenantId,
        UUID submittedByUserId,
        UUID sourceAccountId,
        UUID clearingAccountId,
        BigDecimal amount,
        String currency,
        String category,
        String description,
        ExpenseStatus status,
        UUID reviewedByUserId,
        String rejectionReason,
        UUID transactionGroupId,
        Instant reviewedAt,
        Instant createdAt
) {
    public static ExpenseResponse from(Expense expense) {
        return new ExpenseResponse(
                expense.getId(),
                expense.getTenantId(),
                expense.getSubmittedByUserId(),
                expense.getSourceAccountId(),
                expense.getClearingAccountId(),
                expense.getAmount(),
                expense.getCurrency(),
                expense.getCategory(),
                expense.getDescription(),
                expense.getStatus(),
                expense.getReviewedByUserId(),
                expense.getRejectionReason(),
                expense.getTransactionGroupId(),
                expense.getReviewedAt(),
                expense.getCreatedAt()
        );
    }
}

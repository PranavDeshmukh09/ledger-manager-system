package com.ledgerflow.expense.dto;

import com.ledgerflow.expense.ReviewDecision;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ExpenseReviewRequest(
        @NotNull ReviewDecision decision,
        @Size(max = 500) String reason
) {
}

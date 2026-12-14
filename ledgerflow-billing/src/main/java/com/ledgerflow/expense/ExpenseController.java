package com.ledgerflow.expense;

import com.ledgerflow.common.web.ApiResponse;
import com.ledgerflow.expense.dto.ExpenseResponse;
import com.ledgerflow.expense.dto.ExpenseReviewRequest;
import com.ledgerflow.expense.dto.SubmitExpenseRequest;
import com.ledgerflow.security.LedgerFlowUserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/expenses")
@RequiredArgsConstructor
public class ExpenseController {

    private final ExpenseService expenseService;

    @PostMapping
    public ResponseEntity<ApiResponse<ExpenseResponse>> submitExpense(
            @AuthenticationPrincipal LedgerFlowUserPrincipal principal,
            @Valid @RequestBody SubmitExpenseRequest request
    ) {
        ExpenseResponse response = expenseService.submitExpense(principal.userId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @PostMapping("/{expenseId}/review")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<ExpenseResponse>> reviewExpense(
            @AuthenticationPrincipal LedgerFlowUserPrincipal principal,
            @PathVariable UUID expenseId,
            @Valid @RequestBody ExpenseReviewRequest request
    ) {
        ExpenseResponse response = expenseService.reviewExpense(principal.userId(), expenseId, request);
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<ExpenseResponse>>> listExpenses(
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(expenseService.listExpenses(pageable)));
    }

    @GetMapping("/{expenseId}")
    public ResponseEntity<ApiResponse<ExpenseResponse>> getExpense(@PathVariable UUID expenseId) {
        return ResponseEntity.ok(ApiResponse.ok(expenseService.getExpense(expenseId)));
    }
}

package com.ledgerflow.reconciliation;

import com.ledgerflow.common.web.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/reconciliation")
@RequiredArgsConstructor
public class AdminReconciliationController {

    private final ReconciliationService reconciliationService;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<ReconciliationReport>> getReconciliationStatus() {
        return ResponseEntity.ok(ApiResponse.ok(reconciliationService.reconcileCurrentTenant()));
    }
}

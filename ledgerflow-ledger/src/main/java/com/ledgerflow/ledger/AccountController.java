package com.ledgerflow.ledger;

import com.ledgerflow.common.web.ApiResponse;
import com.ledgerflow.ledger.dto.AccountResponse;
import com.ledgerflow.ledger.dto.CreateAccountRequest;
import com.ledgerflow.ledger.dto.LedgerEntryResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final LedgerService ledgerService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<AccountResponse>> createAccount(
            @Valid @RequestBody CreateAccountRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(ledgerService.createAccount(request)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<AccountResponse>>> listAccounts() {
        return ResponseEntity.ok(ApiResponse.ok(ledgerService.listAccounts()));
    }

    @GetMapping("/{accountId}")
    public ResponseEntity<ApiResponse<AccountResponse>> getAccount(@PathVariable UUID accountId) {
        return ResponseEntity.ok(ApiResponse.ok(ledgerService.getAccount(accountId)));
    }

    @GetMapping("/{accountId}/entries")
    public ResponseEntity<ApiResponse<Page<LedgerEntryResponse>>> getAccountEntries(
            @PathVariable UUID accountId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(ledgerService.getAccountEntries(accountId, pageable)));
    }
}

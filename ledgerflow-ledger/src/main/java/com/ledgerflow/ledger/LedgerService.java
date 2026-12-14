package com.ledgerflow.ledger;

import com.ledgerflow.common.exception.ResourceNotFoundException;
import com.ledgerflow.ledger.dto.AccountResponse;
import com.ledgerflow.ledger.dto.CreateAccountRequest;
import com.ledgerflow.ledger.dto.DepositRequest;
import com.ledgerflow.ledger.dto.LedgerEntryResponse;
import com.ledgerflow.ledger.dto.TransactionResponse;
import com.ledgerflow.ledger.dto.TransferRequest;
import com.ledgerflow.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
public class LedgerService {

    private static final int MAX_OPTIMISTIC_RETRIES = 3;

    private final AccountRepository accountRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final LedgerAtomicExecutor atomicExecutor;
    private final IdempotencyService idempotencyService;

    @Transactional
    public AccountResponse createAccount(CreateAccountRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        Account account = new Account();
        account.setTenantId(tenantId);
        account.setOwnerUserId(request.ownerUserId());
        account.setName(request.name().trim());
        account.setAccountType(request.accountType());
        account.setCurrency(MoneyUtils.normalizeCurrency(request.currency()));
        account.setBalance(MoneyUtils.scale(BigDecimal.ZERO));
        account.setMonthlySpendCap(
                request.monthlySpendCap() != null ? MoneyUtils.normalizePositiveAmount(request.monthlySpendCap()) : null
        );
        account.setStatus(AccountStatus.ACTIVE);
        return AccountResponse.from(accountRepository.save(account));
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listAccounts() {
        UUID tenantId = TenantContext.requireTenantId();
        return accountRepository.findAllByTenantIdOrderByCreatedAtDesc(tenantId).stream()
                .map(AccountResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(UUID accountId) {
        UUID tenantId = TenantContext.requireTenantId();
        Account account = accountRepository.findByIdAndTenantId(accountId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found."));
        return AccountResponse.from(account);
    }

    @Transactional(readOnly = true)
    public Page<LedgerEntryResponse> getAccountEntries(UUID accountId, Pageable pageable) {
        UUID tenantId = TenantContext.requireTenantId();
        accountRepository.findByIdAndTenantId(accountId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found."));
        return ledgerEntryRepository
                .findAllByTenantIdAndAccountIdOrderByCreatedAtDesc(tenantId, accountId, pageable)
                .map(LedgerEntryResponse::from);
    }

    public TransactionResponse transferIdempotent(String idempotencyKey, TransferRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        return idempotencyService.executeIdempotent(
                tenantId,
                "transfer",
                idempotencyKey,
                request,
                TransactionResponse.class,
                () -> executeWithOptimisticRetry(() -> atomicExecutor.executeTransfer(
                        tenantId,
                        request.sourceAccountId(),
                        request.destinationAccountId(),
                        request.amount(),
                        request.currency(),
                        request.reference(),
                        request.description()
                ))
        );
    }

    public TransactionResponse depositIdempotent(String idempotencyKey, DepositRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        return idempotencyService.executeIdempotent(
                tenantId,
                "deposit",
                idempotencyKey,
                request,
                TransactionResponse.class,
                () -> executeWithOptimisticRetry(() -> atomicExecutor.executeDeposit(
                        tenantId,
                        request.destinationAccountId(),
                        request.amount(),
                        request.currency(),
                        request.reference(),
                        request.description()
                ))
        );
    }

    public TransactionResponse executeInternalTransfer(
            UUID tenantId,
            UUID sourceAccountId,
            UUID destinationAccountId,
            BigDecimal amount,
            String currency,
            String reference,
            String description
    ) {
        return executeWithOptimisticRetry(() -> atomicExecutor.executeTransfer(
                tenantId,
                sourceAccountId,
                destinationAccountId,
                amount,
                currency,
                reference,
                description
        ));
    }

    private <T> T executeWithOptimisticRetry(Supplier<T> operation) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            return operation.get();
        }
        int attempt = 0;
        while (true) {
            attempt++;
            try {
                return operation.get();
            } catch (OptimisticLockingFailureException ex) {
                if (attempt >= MAX_OPTIMISTIC_RETRIES) {
                    throw ex;
                }
            }
        }
    }
}

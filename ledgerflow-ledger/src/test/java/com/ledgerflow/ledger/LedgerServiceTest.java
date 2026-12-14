package com.ledgerflow.ledger;

import com.ledgerflow.ledger.dto.TransactionResponse;
import com.ledgerflow.ledger.dto.TransferRequest;
import com.ledgerflow.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LedgerServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private LedgerAtomicExecutor atomicExecutor;

    @Mock
    private IdempotencyService idempotencyService;

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void retriesOnOptimisticLockingFailure() {
        UUID tenantId = UUID.randomUUID();
        UUID srcId = UUID.randomUUID();
        UUID dstId = UUID.randomUUID();
        TenantContext.setTenantId(tenantId);

        LedgerService service = new LedgerService(
                accountRepository,
                ledgerEntryRepository,
                atomicExecutor,
                idempotencyService
        );

        TransferRequest request = new TransferRequest(
                srcId, dstId, new BigDecimal("25.00"), "USD", "ref", "retry"
        );
        TransactionResponse expected = new TransactionResponse(
                UUID.randomUUID(),
                tenantId,
                srcId,
                dstId,
                new BigDecimal("25.0000"),
                "USD",
                new BigDecimal("75.0000"),
                new BigDecimal("25.0000"),
                "ref",
                Instant.now()
        );

        when(idempotencyService.executeIdempotent(
                eq(tenantId),
                eq("transfer"),
                eq("idem-1"),
                eq(request),
                eq(TransactionResponse.class),
                any()
        )).thenAnswer(inv -> {
            @SuppressWarnings("unchecked")
            Supplier<TransactionResponse> supplier = inv.getArgument(5);
            return supplier.get();
        });

        when(atomicExecutor.executeTransfer(tenantId, srcId, dstId, request.amount(), "USD", "ref", "retry"))
                .thenThrow(new OptimisticLockingFailureException("version conflict"))
                .thenReturn(expected);

        TransactionResponse actual = service.transferIdempotent("idem-1", request);

        assertThat(actual).isEqualTo(expected);
        verify(atomicExecutor, times(2))
                .executeTransfer(tenantId, srcId, dstId, request.amount(), "USD", "ref", "retry");
    }
}

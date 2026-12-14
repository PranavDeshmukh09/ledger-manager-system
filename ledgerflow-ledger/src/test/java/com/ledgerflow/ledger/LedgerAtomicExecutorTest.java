package com.ledgerflow.ledger;

import com.ledgerflow.common.exception.InsufficientFundsException;
import com.ledgerflow.ledger.dto.TransactionResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LedgerAtomicExecutorTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private LedgerAtomicExecutor executor;

    @BeforeEach
    void setUp() {
        executor = new LedgerAtomicExecutor(accountRepository, ledgerEntryRepository, eventPublisher);
    }

    @Test
    void createsBalancedDebitAndCreditEntriesAndUpdatesBalances() {
        UUID tenantId = UUID.randomUUID();
        UUID srcId = UUID.randomUUID();
        UUID dstId = UUID.randomUUID();

        Account source = account(srcId, tenantId, AccountType.WALLET, "USD", "250.0000");
        Account destination = account(dstId, tenantId, AccountType.WALLET, "USD", "10.0000");

        when(accountRepository.findByIdAndTenantId(srcId, tenantId)).thenReturn(Optional.of(source));
        when(accountRepository.findByIdAndTenantId(dstId, tenantId)).thenReturn(Optional.of(destination));

        TransactionResponse response = executor.executeTransfer(
                tenantId, srcId, dstId, new BigDecimal("100.00"), "USD", "inv-1", "Software license"
        );

        assertThat(response.sourceBalanceAfter()).isEqualByComparingTo("150.0000");
        assertThat(response.destinationBalanceAfter()).isEqualByComparingTo("110.0000");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<LedgerEntry>> entriesCaptor = ArgumentCaptor.forClass(List.class);
        verify(ledgerEntryRepository).saveAll(entriesCaptor.capture());

        List<LedgerEntry> entries = entriesCaptor.getValue();
        assertThat(entries).hasSize(2);
        assertThat(entries.get(0).getTransactionGroupId()).isEqualTo(entries.get(1).getTransactionGroupId());
        assertThat(entries.get(0).getEntryType()).isEqualTo(EntryType.DEBIT);
        assertThat(entries.get(0).getAccountId()).isEqualTo(srcId);
        assertThat(entries.get(1).getEntryType()).isEqualTo(EntryType.CREDIT);
        assertThat(entries.get(1).getAccountId()).isEqualTo(dstId);
        assertThat(entries.get(0).getAmount()).isEqualByComparingTo(entries.get(1).getAmount());
    }

    @Test
    void rejectsWalletOverdraftWhileAllowingTreasuryOverdraft() {
        UUID tenantId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        UUID dstId = UUID.randomUUID();

        Account wallet = account(walletId, tenantId, AccountType.WALLET, "USD", "20.0000");
        Account destination = account(dstId, tenantId, AccountType.WALLET, "USD", "0.0000");

        when(accountRepository.findByIdAndTenantId(walletId, tenantId)).thenReturn(Optional.of(wallet));
        when(accountRepository.findByIdAndTenantId(dstId, tenantId)).thenReturn(Optional.of(destination));

        assertThatThrownBy(() -> executor.executeTransfer(
                tenantId, walletId, dstId, new BigDecimal("50.00"), "USD", "ref", "overdraft"
        )).isInstanceOf(InsufficientFundsException.class);

        Account treasury = account(walletId, tenantId, AccountType.TREASURY, "USD", "0.0000");
        when(accountRepository.findByIdAndTenantId(walletId, tenantId)).thenReturn(Optional.of(treasury));
        when(accountRepository.saveAllAndFlush(anyList())).thenAnswer(inv -> inv.getArgument(0));

        TransactionResponse treasuryResult = executor.executeTransfer(
                tenantId, walletId, dstId, new BigDecimal("50.00"), "USD", "ref", "funding"
        );
        assertThat(treasuryResult.sourceBalanceAfter()).isEqualByComparingTo("-50.0000");
        assertThat(treasuryResult.destinationBalanceAfter()).isEqualByComparingTo("50.0000");
    }

    private Account account(UUID id, UUID tenantId, AccountType type, String currency, String balance) {
        Account a = new Account();
        a.setId(id);
        a.setTenantId(tenantId);
        a.setName(type.name());
        a.setAccountType(type);
        a.setCurrency(currency);
        a.setBalance(new BigDecimal(balance));
        a.setStatus(AccountStatus.ACTIVE);
        return a;
    }
}

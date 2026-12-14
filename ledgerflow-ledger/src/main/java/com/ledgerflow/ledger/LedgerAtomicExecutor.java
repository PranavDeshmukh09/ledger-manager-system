package com.ledgerflow.ledger;

import com.ledgerflow.common.event.TransactionCompletedEvent;
import com.ledgerflow.common.exception.DomainException;
import com.ledgerflow.common.exception.InsufficientFundsException;
import com.ledgerflow.common.exception.ResourceNotFoundException;
import com.ledgerflow.ledger.dto.TransactionResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class LedgerAtomicExecutor {

    private final AccountRepository accountRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public TransactionResponse executeTransfer(
            UUID tenantId,
            UUID sourceAccountId,
            UUID destinationAccountId,
            BigDecimal amount,
            String currency,
            String reference,
            String description
    ) {
        if (sourceAccountId.equals(destinationAccountId)) {
            throw new DomainException(
                    HttpStatus.BAD_REQUEST,
                    "invalid_transfer",
                    "Source and destination accounts must be different."
            );
        }

        BigDecimal normalizedAmount = MoneyUtils.normalizePositiveAmount(amount);
        String normalizedCurrency = MoneyUtils.normalizeCurrency(currency);

        Account source = accountRepository.findByIdAndTenantId(sourceAccountId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Source account not found."));
        Account destination = accountRepository.findByIdAndTenantId(destinationAccountId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Destination account not found."));

        validateAccountForTransfer(source, normalizedCurrency, "Source");
        validateAccountForTransfer(destination, normalizedCurrency, "Destination");

        if (requiresPositiveBalance(source.getAccountType())
                && source.getBalance().compareTo(normalizedAmount) < 0) {
            throw new InsufficientFundsException("Insufficient balance on source account.");
        }

        return postDoubleEntry(
                tenantId,
                source,
                destination,
                normalizedAmount,
                normalizedCurrency,
                reference,
                description
        );
    }

    @Transactional
    public TransactionResponse executeDeposit(
            UUID tenantId,
            UUID destinationAccountId,
            BigDecimal amount,
            String currency,
            String reference,
            String description
    ) {
        BigDecimal normalizedAmount = MoneyUtils.normalizePositiveAmount(amount);
        String normalizedCurrency = MoneyUtils.normalizeCurrency(currency);

        Account destination = accountRepository.findByIdAndTenantId(destinationAccountId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Destination account not found."));
        validateAccountForTransfer(destination, normalizedCurrency, "Destination");

        Account fundingSource = accountRepository
                .findFirstByTenantIdAndAccountTypeAndCurrency(tenantId, AccountType.EXTERNAL_FUNDING, normalizedCurrency)
                .orElseGet(() -> createExternalFundingAccount(tenantId, normalizedCurrency));

        return postDoubleEntry(
                tenantId,
                fundingSource,
                destination,
                normalizedAmount,
                normalizedCurrency,
                reference,
                description
        );
    }

    private TransactionResponse postDoubleEntry(
            UUID tenantId,
            Account source,
            Account destination,
            BigDecimal amount,
            String currency,
            String reference,
            String description
    ) {
        source.setBalance(MoneyUtils.scale(source.getBalance().subtract(amount)));
        destination.setBalance(MoneyUtils.scale(destination.getBalance().add(amount)));

        accountRepository.saveAllAndFlush(List.of(source, destination));

        UUID transactionGroupId = UUID.randomUUID();

        LedgerEntry debitEntry = new LedgerEntry();
        debitEntry.setTenantId(tenantId);
        debitEntry.setTransactionGroupId(transactionGroupId);
        debitEntry.setAccountId(source.getId());
        debitEntry.setEntryType(EntryType.DEBIT);
        debitEntry.setAmount(amount);
        debitEntry.setCurrency(currency);
        debitEntry.setReference(reference);
        debitEntry.setDescription(description);

        LedgerEntry creditEntry = new LedgerEntry();
        creditEntry.setTenantId(tenantId);
        creditEntry.setTransactionGroupId(transactionGroupId);
        creditEntry.setAccountId(destination.getId());
        creditEntry.setEntryType(EntryType.CREDIT);
        creditEntry.setAmount(amount);
        creditEntry.setCurrency(currency);
        creditEntry.setReference(reference);
        creditEntry.setDescription(description);

        ledgerEntryRepository.saveAll(List.of(debitEntry, creditEntry));

        Instant now = Instant.now();
        eventPublisher.publishEvent(new TransactionCompletedEvent(
                tenantId,
                transactionGroupId,
                source.getId(),
                destination.getId(),
                amount,
                currency,
                reference,
                now
        ));

        return new TransactionResponse(
                transactionGroupId,
                tenantId,
                source.getId(),
                destination.getId(),
                amount,
                currency,
                source.getBalance(),
                destination.getBalance(),
                reference,
                now
        );
    }

    private Account createExternalFundingAccount(UUID tenantId, String currency) {
        Account funding = new Account();
        funding.setTenantId(tenantId);
        funding.setName("External Funding Clearing (" + currency + ")");
        funding.setAccountType(AccountType.EXTERNAL_FUNDING);
        funding.setCurrency(currency);
        funding.setBalance(MoneyUtils.scale(BigDecimal.ZERO));
        funding.setStatus(AccountStatus.ACTIVE);
        return accountRepository.saveAndFlush(funding);
    }

    private void validateAccountForTransfer(Account account, String expectedCurrency, String label) {
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new DomainException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "account_inactive",
                    label + " account is not active."
            );
        }
        if (!account.getCurrency().equalsIgnoreCase(expectedCurrency)) {
            throw new DomainException(
                    HttpStatus.BAD_REQUEST,
                    "currency_mismatch",
                    label + " account currency does not match transaction currency."
            );
        }
    }

    private boolean requiresPositiveBalance(AccountType type) {
        return type != AccountType.TREASURY && type != AccountType.EXTERNAL_FUNDING;
    }
}

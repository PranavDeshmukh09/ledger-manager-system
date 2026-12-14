package com.ledgerflow.ledger.dto;

import com.ledgerflow.ledger.EntryType;
import com.ledgerflow.ledger.LedgerEntry;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LedgerEntryResponse(
        UUID id,
        UUID transactionGroupId,
        UUID accountId,
        EntryType entryType,
        BigDecimal amount,
        String currency,
        String reference,
        String description,
        Instant createdAt
) {
    public static LedgerEntryResponse from(LedgerEntry entry) {
        return new LedgerEntryResponse(
                entry.getId(),
                entry.getTransactionGroupId(),
                entry.getAccountId(),
                entry.getEntryType(),
                entry.getAmount(),
                entry.getCurrency(),
                entry.getReference(),
                entry.getDescription(),
                entry.getCreatedAt()
        );
    }
}

package com.ledgerflow.ledger;

import com.ledgerflow.common.port.AccountProvisioningPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AccountProvisioningAdapter implements AccountProvisioningPort {

    private final AccountRepository accountRepository;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public UUID createTreasuryAccount(UUID tenantId, String currency) {
        Account treasury = new Account();
        treasury.setTenantId(tenantId);
        treasury.setName("Organizational Treasury (" + currency + ")");
        treasury.setAccountType(AccountType.TREASURY);
        treasury.setCurrency(currency);
        treasury.setBalance(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_EVEN));
        treasury.setStatus(AccountStatus.ACTIVE);
        return accountRepository.save(treasury).getId();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public UUID createPersonalWallet(UUID tenantId, UUID userId, String ownerName, String currency) {
        Account wallet = new Account();
        wallet.setTenantId(tenantId);
        wallet.setOwnerUserId(userId);
        wallet.setName(ownerName + " Wallet (" + currency + ")");
        wallet.setAccountType(AccountType.WALLET);
        wallet.setCurrency(currency);
        wallet.setBalance(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_EVEN));
        wallet.setStatus(AccountStatus.ACTIVE);
        return accountRepository.save(wallet).getId();
    }
}

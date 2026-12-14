package com.ledgerflow.common.port;

import java.util.UUID;

public interface AccountProvisioningPort {

    UUID createTreasuryAccount(UUID tenantId, String currency);

    UUID createPersonalWallet(UUID tenantId, UUID userId, String ownerName, String currency);
}

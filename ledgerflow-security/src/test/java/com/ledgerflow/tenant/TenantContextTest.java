package com.ledgerflow.tenant;

import com.ledgerflow.common.exception.TenantAccessDeniedException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TenantContextTest {

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void storesAndClearsTenantId() {
        UUID tenantId = UUID.randomUUID();
        TenantContext.setTenantId(tenantId);

        assertThat(TenantContext.getTenantId()).isEqualTo(tenantId);
        assertThat(TenantContext.requireTenantId()).isEqualTo(tenantId);

        TenantContext.clear();
        assertThat(TenantContext.getTenantId()).isNull();
    }

    @Test
    void throwsWhenTenantContextIsMissing() {
        assertThatThrownBy(TenantContext::requireTenantId)
                .isInstanceOf(TenantAccessDeniedException.class);
    }
}
